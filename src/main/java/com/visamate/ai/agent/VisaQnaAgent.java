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
 * 비자 Q&A. 첨부한 공식 문서(OfficialSource) 안에서만 답하고, 근거가 없으면 answerable=false.
 *
 * 프롬프트 캐싱: [시스템 프롬프트] [근거 문서 묶음] 두 블록을 앞에 고정하고 각각 cache_control.
 * 근거 묶음은 id 순으로 정렬해, 같은 문서 조합이면 바이트가 같아 캐시에 맞는다. 질문은 user 메시지에만 넣는다.
 */
@Component
@RequiredArgsConstructor
public class VisaQnaAgent {

    static final String PROMPT = "visa-qna";

    private static final Map<String, Object> SCHEMA;

    static {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("answerable", Schemas.bool("근거 문서 안에서 답할 수 있으면 true"));
        props.put("answer", Schemas.string("한국어 답변. answerable=false면 확인되지 않는다는 안내"));
        props.put("usedSourceIds", Schemas.array(Schemas.integer(), "답변에 실제로 쓴 근거 문서 id"));
        SCHEMA = Schemas.object(props);
    }

    private final AiCallExecutor executor;
    private final PromptLoader promptLoader;
    private final AiProperties properties;

    public record Source(Long id, String title, String url, String content) {
    }

    public record Output(Boolean answerable, String answer, List<Long> usedSourceIds) {
    }

    /** @param sources 첨부할 근거 (id 오름차순). 비어 있으면 부르지 않는다 */
    public AiResult<Output> ask(Long userId, String visaNames, List<Source> sources, String question) {
        LlmRequest request = new LlmRequest(
                AgentType.VISA_QNA,
                List.of(new LlmRequest.SystemBlock(promptLoader.system(PROMPT), true),
                        new LlmRequest.SystemBlock(sourceBlock(visaNames, sources), true)),
                "<question>\n" + Schemas.neutralize(question, "question") + "\n</question>",
                SCHEMA,
                properties.maxTokens().qna());
        return executor.execute(userId, request, Output.class,
                out -> out.answerable() != null && out.answer() != null && !out.answer().isBlank()
                        && out.usedSourceIds() != null);
    }

    static String sourceBlock(String visaNames, List<Source> sources) {
        StringBuilder sb = new StringBuilder("[공식 문서] 대상 비자: ").append(visaNames).append('\n');
        for (Source source : sources) {
            sb.append("<source id=\"").append(source.id()).append("\" title=\"")
                    .append(source.title().replace("\"", "'")).append("\">\n")
                    .append(Schemas.neutralize(source.content(), "source").strip())
                    .append("\n</source>\n");
        }
        return sb.toString();
    }
}
