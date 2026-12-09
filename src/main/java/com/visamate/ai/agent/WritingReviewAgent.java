package com.visamate.ai.agent;

import com.visamate.ai.client.LlmRequest;
import com.visamate.ai.config.AiProperties;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.prompt.PromptLoader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 이유서·계획서 첨삭. 시스템 프롬프트만 캐시 대상이고 글 본문은 user 메시지로 보낸다.
 */
@Component
@RequiredArgsConstructor
public class WritingReviewAgent {

    static final String PROMPT = "writing-review";

    private static final Map<String, Object> SCHEMA;

    static {
        Map<String, Object> improvement = new LinkedHashMap<>();
        improvement.put("point", Schemas.string("고칠 부분 (짧게)"));
        improvement.put("suggestion", Schemas.string("구체적인 수정 제안"));

        Map<String, Object> props = new LinkedHashMap<>();
        props.put("summary", Schemas.string("전체 평가 2~3문장"));
        props.put("strengths", Schemas.array(Schemas.string("잘한 점"), "잘한 점 1~3개"));
        props.put("improvements", Schemas.array(Schemas.object(improvement), "개선점 1~5개"));
        SCHEMA = Schemas.object(props);
    }

    private final AiCallExecutor executor;
    private final PromptLoader promptLoader;
    private final AiProperties properties;

    public record Improvement(String point, String suggestion) {
    }

    public record Output(String summary, List<String> strengths, List<Improvement> improvements) {
    }

    public AiResult<Output> review(Long userId, String writingTypeLabel, String visaName, String content) {
        String visa = visaName == null ? "" : " visa=\"" + visaName.replace("\"", "'") + "\"";
        LlmRequest request = new LlmRequest(
                AgentType.WRITING_REVIEW,
                List.of(new LlmRequest.SystemBlock(promptLoader.system(PROMPT), true)),
                "<writing type=\"" + writingTypeLabel + "\"" + visa + ">\n"
                        + Schemas.neutralize(content, "writing") + "\n</writing>",
                SCHEMA,
                properties.maxTokens().writing());
        return executor.execute(userId, request, Output.class,
                out -> out.summary() != null && !out.summary().isBlank()
                        && out.strengths() != null && out.improvements() != null
                        && out.improvements().stream().allMatch(i -> i != null && i.point() != null && i.suggestion() != null));
    }
}
