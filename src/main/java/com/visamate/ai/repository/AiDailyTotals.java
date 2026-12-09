package com.visamate.ai.repository;

/** AiCallLogRepository.sumByDate 집계 결과 (JPQL 생성자 표현식) */
public record AiDailyTotals(
        long calls, long successCalls, long systemCalls,
        long inputTokens, long outputTokens, long cacheReadTokens, long cacheCreationTokens,
        long billableInputTokens, long billableOutputTokens,
        long billableCacheReadTokens, long billableCacheCreationTokens
) {
}
