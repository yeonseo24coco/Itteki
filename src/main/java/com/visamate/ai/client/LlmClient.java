package com.visamate.ai.client;

/**
 * LLM 호출 추상화. 구현은 설정 visamate.ai.mode로 하나만 빈으로 뜬다.
 * - {@link AnthropicLlmClient}: Claude API (prod)
 * - {@link FakeLlmClient}: API 호출 없이 결정적인 가짜 응답 (local·test)
 *
 * LLM 호출은 ai 패키지 안에서만 한다. 한도 확인·로그 기록은 {@link com.visamate.ai.agent.AiCallExecutor}가 맡는다.
 */
public interface LlmClient {

    /**
     * @throws LlmUnavailableException 자격 증명 없음·네트워크·API 오류 (SDK 기본 재시도 후)
     */
    LlmResponse complete(LlmRequest request);

    /** AiCallLog.model에 남길 이름. 가짜 클라이언트는 "fake" */
    String modelName();
}
