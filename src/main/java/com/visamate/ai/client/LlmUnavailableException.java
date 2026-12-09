package com.visamate.ai.client;

/**
 * LLM을 쓸 수 없음 (자격 증명 없음, 네트워크, API 오류). 호출 측에서 503 AI_UNAVAILABLE로 바꾼다.
 * message는 로그에 남으므로 사용자 입력·키를 넣지 않는다.
 */
public class LlmUnavailableException extends RuntimeException {

    public LlmUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
