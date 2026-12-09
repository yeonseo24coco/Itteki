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
import java.util.regex.Pattern;

/**
 * 상황 설명(한국어) → 일본어 정중체 문장 + 히라가나 읽기 + 한국어 뜻 + 짧은 메모.
 * reading이 히라가나(와 문장부호·숫자)로만 되어 있지 않으면 잘못된 응답으로 보고 1번 다시 부른다.
 */
@Component
@RequiredArgsConstructor
public class PhraseAgent {

    static final String PROMPT = "phrase";

    /** 히라가나 + 공통 문자(문장부호·공백·숫자·장음 ー). 한자·가타카나·라틴 문자는 불가 */
    private static final Pattern HIRAGANA_ONLY = Pattern.compile("^[\\p{IsHiragana}\\p{IsCommon}]+$");
    private static final Pattern HAS_HIRAGANA = Pattern.compile("\\p{IsHiragana}");
    private static final Pattern LATIN = Pattern.compile("\\p{IsLatin}");

    private static final Map<String, Object> SCHEMA;

    static {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("japanese", Schemas.string("일본어 정중체(です・ます) 문장"));
        props.put("reading", Schemas.string("japanese 전체를 히라가나로만 쓴 읽기"));
        props.put("korean", Schemas.string("한국어 뜻"));
        props.put("note", Schemas.string("사용 팁 한 문장 (한국어)"));
        SCHEMA = Schemas.object(props);
    }

    private final AiCallExecutor executor;
    private final PromptLoader promptLoader;
    private final AiProperties properties;

    public record Output(String japanese, String reading, String korean, String note) {
    }

    public AiResult<Output> generate(Long userId, String situation) {
        LlmRequest request = new LlmRequest(
                AgentType.PHRASE,
                List.of(new LlmRequest.SystemBlock(promptLoader.system(PROMPT), true)),
                "<situation>\n" + Schemas.neutralize(situation, "situation") + "\n</situation>",
                SCHEMA,
                properties.maxTokens().phrase());
        return executor.execute(userId, request, Output.class, PhraseAgent::valid);
    }

    static boolean valid(Output out) {
        return notBlank(out.japanese()) && notBlank(out.korean()) && out.note() != null
                && isHiraganaReading(out.reading());
    }

    static boolean isHiraganaReading(String reading) {
        return notBlank(reading) && HIRAGANA_ONLY.matcher(reading).matches()
                && HAS_HIRAGANA.matcher(reading).find() && !LATIN.matcher(reading).find();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
