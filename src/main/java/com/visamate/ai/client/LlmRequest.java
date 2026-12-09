package com.visamate.ai.client;

import com.visamate.ai.entity.AgentType;

import java.util.List;
import java.util.Map;

/**
 * 한 번의 LLM 요청.
 *
 * 프롬프트 캐싱을 위해 바뀌지 않는 부분(시스템 프롬프트, Q&A 근거 문서 묶음)은 systemBlocks 앞쪽에 두고
 * cache=true로 표시한다. 사용자 입력처럼 매번 바뀌는 값은 userMessage에만 넣는다.
 *
 * @param jsonSchema 구조화 출력(output_config.format) JSON Schema. 모든 object에 additionalProperties=false
 */
public record LlmRequest(
        AgentType agentType,
        List<SystemBlock> systemBlocks,
        String userMessage,
        Map<String, Object> jsonSchema,
        long maxTokens
) {

    public record SystemBlock(String text, boolean cache) {
    }
}
