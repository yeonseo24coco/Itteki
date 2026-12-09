package com.visamate.ai.service;

import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.AiCallLog;
import com.visamate.ai.repository.AiCallLogRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 시스템 호출(user 없음, 예: ModerationAgent)의 에이전트별 일일 한도.
 *
 * 잠글 사용자 행이 없으므로 JVM 안 락으로 "오늘 건수 세기 → 예약 로그 insert"를 직렬화하고, 락 안에서
 * 트랜잭션을 커밋까지 끝낸다. 비용 상한용 소프트 한도라 서버가 여러 대면 대수만큼 조금 넘을 수 있다.
 * (클래스에 @Transactional을 두지 않는다: 락을 푼 뒤 커밋되면 직렬화가 깨진다)
 */
@Component
@RequiredArgsConstructor
public class AiSystemQuota {

    private final AiCallLogRepository aiCallLogRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock();

    /**
     * @return 예약된 AiCallLog id
     * @throws BusinessException 429 AI_DAILY_LIMIT_EXCEEDED (호출 측이 건너뛴다)
     */
    public Long reserve(AgentType agentType, String model, int dailyLimit) {
        lock.lock();
        try {
            return transactionTemplate.execute(status -> {
                LocalDate today = LocalDate.now(clock);
                if (aiCallLogRepository.countByUserIsNullAndAgentTypeAndUsageDate(agentType, today) >= dailyLimit) {
                    throw new BusinessException(ErrorCode.AI_DAILY_LIMIT_EXCEEDED);
                }
                return aiCallLogRepository.save(AiCallLog.reserve(null, agentType, model, today)).getId();
            });
        } finally {
            lock.unlock();
        }
    }
}
