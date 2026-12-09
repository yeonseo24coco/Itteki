package com.visamate.ai.service;

import com.visamate.ai.client.LlmUsage;
import com.visamate.ai.config.AiProperties;
import com.visamate.ai.dto.AiUsageResponse;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.AiCallLog;
import com.visamate.ai.repository.AiCallLogRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.user.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/**
 * 사용자별 일일 AI 사용 한도와 호출 로그.
 *
 * 동시성: reserve()는 사용자 행(users)에 비관적 쓰기 락(SELECT ... FOR UPDATE)을 건 뒤
 * "오늘 호출 수 세기 → 한도 미만이면 예약 로그 insert"를 한 트랜잭션에서 한다. 같은 사용자의 동시 요청은
 * 이 락에서 줄을 서므로, 두 요청이 같은 count를 보고 둘 다 통과하는 일이 없다 (서버가 여러 대여도 DB 락이라 유효).
 * 락은 count·insert 동안만 잡고, LLM 호출은 커밋 뒤 트랜잭션 밖에서 한다.
 * 예약 행이 바로 count에 잡히므로 진행 중인 호출도 한도에 포함된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiUsageService {

    private final AiCallLogRepository aiCallLogRepository;
    private final AiProperties properties;
    private final EntityManager entityManager;
    private final Clock clock;

    /**
     * 한도를 확인하고 호출 1건을 예약한다.
     *
     * @return 예약된 AiCallLog id (끝나면 {@link #finish}로 채운다)
     * @throws BusinessException 429 AI_DAILY_LIMIT_EXCEEDED
     */
    @Transactional
    public Long reserve(Long userId, AgentType agentType, String model) {
        User user = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        LocalDate today = today();
        if (aiCallLogRepository.countByUserIdAndUsageDate(userId, today) >= properties.dailyLimitPerUser()) {
            throw new BusinessException(ErrorCode.AI_DAILY_LIMIT_EXCEEDED);
        }
        return aiCallLogRepository.save(AiCallLog.reserve(user, agentType, model, today)).getId();
    }

    /** 예약한 로그를 결과로 채운다. errorMessage는 코드성 문자열만 (사용자 입력 금지) */
    @Transactional
    public void finish(Long logId, boolean success, int attempts, long latencyMs, LlmUsage usage, String errorMessage) {
        LlmUsage u = usage == null ? LlmUsage.ZERO : usage;
        aiCallLogRepository.findById(logId).ifPresent(log -> log.finish(success, attempts, latencyMs,
                u.inputTokens(), u.outputTokens(), u.cacheReadTokens(), u.cacheCreationTokens(), errorMessage));
    }

    public AiUsageResponse getUsage(Long userId) {
        long used = aiCallLogRepository.countByUserIdAndUsageDate(userId, today());
        int limit = properties.dailyLimitPerUser();
        return new AiUsageResponse(used, limit, Math.max(0, limit - used));
    }

    public long remaining(Long userId) {
        return getUsage(userId).remaining();
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
