package com.visamate.ai.client;

/**
 * @param text       모델이 돌려준 텍스트 블록을 이어 붙인 것 (구조화 출력이면 JSON 문자열)
 * @param stopReason end_turn / max_tokens / refusal ... (없으면 null)
 */
public record LlmResponse(String text, String stopReason, LlmUsage usage) {

    public static final String STOP_REFUSAL = "refusal";
    public static final String STOP_MAX_TOKENS = "max_tokens";

    public boolean isRefusal() {
        return STOP_REFUSAL.equals(stopReason);
    }

    /** max_tokens에 걸려 JSON이 잘렸을 수 있다 */
    public boolean isTruncated() {
        return STOP_MAX_TOKENS.equals(stopReason);
    }
}
