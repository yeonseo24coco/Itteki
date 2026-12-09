package com.visamate.ai.prompt;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * resources/prompts/{name}.txt 를 읽어 캐시한다. 모든 에이전트 프롬프트 앞에 _common.txt(공통 규칙)를 붙인다.
 *
 * 프롬프트는 요청마다 바뀌지 않는 고정 텍스트여야 한다 (프롬프트 캐싱 접두부).
 * 날짜·사용자 입력 같은 가변 값은 여기 넣지 말고 user 메시지로 보낸다.
 */
@Component
public class PromptLoader {

    static final String COMMON = "_common";

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    /** 공통 규칙 + 에이전트 프롬프트 */
    public String system(String name) {
        return cache.computeIfAbsent("system:" + name, key -> read(COMMON) + "\n\n" + read(name));
    }

    String read(String name) {
        ClassPathResource resource = new ClassPathResource("prompts/" + name + ".txt");
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("프롬프트 파일을 읽지 못했습니다: prompts/" + name + ".txt", e);
        }
    }
}
