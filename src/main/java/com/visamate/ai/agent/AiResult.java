package com.visamate.ai.agent;

/**
 * 에이전트 호출 결과. refused=true면 모델이 답변을 거절한 것(stop_reason=refusal)이고 value는 null.
 * Haiku 5.5는 서버측 fallback이 없으므로 호출 측이 "답변할 수 없는 질문이에요" 형태의 정상 응답으로 바꾼다.
 */
public record AiResult<T>(T value, boolean refused) {

    public static <T> AiResult<T> ok(T value) {
        return new AiResult<>(value, false);
    }

    public static <T> AiResult<T> refusal() {
        return new AiResult<>(null, true);
    }
}
