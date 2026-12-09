package com.visamate.ai.client;

/** 토큰 사용량. 재시도한 호출은 더해서 한 로그에 남긴다 */
public record LlmUsage(long inputTokens, long outputTokens, long cacheReadTokens, long cacheCreationTokens) {

    public static final LlmUsage ZERO = new LlmUsage(0, 0, 0, 0);

    public LlmUsage plus(LlmUsage other) {
        if (other == null) {
            return this;
        }
        return new LlmUsage(inputTokens + other.inputTokens, outputTokens + other.outputTokens,
                cacheReadTokens + other.cacheReadTokens, cacheCreationTokens + other.cacheCreationTokens);
    }
}
