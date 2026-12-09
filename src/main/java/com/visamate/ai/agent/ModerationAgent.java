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
 * 신고된 게시글·댓글의 규칙 위반 가능성 판별 (관리자 참고용). 시스템 호출이라 사용자 한도 대신
 * 시스템 일일 한도(visamate.ai.moderation-daily-limit)를 쓴다. 상태 변경은 하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ModerationAgent {

    static final String PROMPT = "moderation";

    public enum Verdict { LIKELY_VIOLATION, UNCLEAR, LIKELY_OK }

    private static final Map<String, Object> SCHEMA;

    static {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("verdict", Map.of("type", "string",
                "enum", List.of("LIKELY_VIOLATION", "UNCLEAR", "LIKELY_OK"),
                "description", "위반 가능성 판별"));
        props.put("categories", Schemas.array(Schemas.string("위반 범주 이름"), "해당 위반 범주, 없으면 빈 배열"));
        props.put("summary", Schemas.string("한국어 2~3문장 판별 근거"));
        SCHEMA = Schemas.object(props);
    }

    private final AiCallExecutor executor;
    private final PromptLoader promptLoader;
    private final AiProperties properties;

    public record Output(Verdict verdict, List<String> categories, String summary) {
    }

    /**
     * @param targetLabel "게시글" / "댓글"
     * @param title       게시글 제목 (댓글이면 null)
     * @throws com.visamate.global.exception.BusinessException 시스템 한도 초과(429)·잘못된 응답(502)·사용 불가(503)
     */
    public AiResult<Output> judge(String targetLabel, String title, String content, List<String> reasons) {
        StringBuilder user = new StringBuilder("<reasons>\n");
        for (String reason : reasons) {
            user.append("- ").append(Schemas.neutralize(reason, "reasons")).append('\n');
        }
        user.append("</reasons>\n<content type=\"").append(targetLabel).append("\">\n");
        if (title != null) {
            user.append("제목: ").append(Schemas.neutralize(title, "content")).append('\n');
        }
        user.append(Schemas.neutralize(content, "content")).append("\n</content>");

        LlmRequest request = new LlmRequest(
                AgentType.MODERATION,
                List.of(new LlmRequest.SystemBlock(promptLoader.system(PROMPT), true)),
                user.toString(),
                SCHEMA,
                properties.maxTokens().moderation());
        return executor.executeSystem(properties.moderationDailyLimit(), request, Output.class,
                out -> out.verdict() != null && out.categories() != null
                        && out.summary() != null && !out.summary().isBlank());
    }
}
