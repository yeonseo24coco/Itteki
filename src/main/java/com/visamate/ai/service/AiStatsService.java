package com.visamate.ai.service;

import com.visamate.ai.client.FakeLlmClient;
import com.visamate.ai.config.AiProperties;
import com.visamate.ai.dto.AiDailyStats;
import com.visamate.ai.repository.AiCallLogRepository;
import com.visamate.ai.repository.AiDailyTotals;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * 관리자 대시보드용 AI 사용 통계. 쿼리 2번 (합계 1 + 에이전트별 1).
 * 예상 비용 = 토큰 × 설정 단가(USD/100만 토큰). API의 input_tokens에는 캐시 읽기·쓰기 토큰이 포함되지 않으므로
 * 네 종류를 각각의 단가로 더한다. 가짜(fake) 호출은 비용에서 뺀다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiStatsService {

    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    private final AiCallLogRepository aiCallLogRepository;
    private final AiProperties properties;

    /** @param date Asia/Seoul 기준 날짜 (AiCallLog.usageDate) */
    public AiDailyStats getDailyStats(LocalDate date) {
        AiDailyTotals t = aiCallLogRepository.sumByDate(date, FakeLlmClient.MODEL);
        List<AiDailyStats.AgentCount> byAgent = aiCallLogRepository.countByAgent(date).stream()
                .sorted(Comparator.comparing(AiDailyStats.AgentCount::agentType))
                .toList();
        return new AiDailyStats(date, t.calls(), t.successCalls(), t.systemCalls(),
                t.inputTokens(), t.outputTokens(), t.cacheReadTokens(), t.cacheCreationTokens(),
                estimateCost(t), byAgent);
    }

    BigDecimal estimateCost(AiDailyTotals t) {
        AiProperties.Pricing p = properties.pricing();
        BigDecimal perMillion = p.inputPerMtok().multiply(BigDecimal.valueOf(t.billableInputTokens()))
                .add(p.outputPerMtok().multiply(BigDecimal.valueOf(t.billableOutputTokens())))
                .add(p.cacheReadPerMtok().multiply(BigDecimal.valueOf(t.billableCacheReadTokens())))
                .add(p.cacheWritePerMtok().multiply(BigDecimal.valueOf(t.billableCacheCreationTokens())));
        return perMillion.divide(MILLION, 6, RoundingMode.HALF_UP);
    }
}
