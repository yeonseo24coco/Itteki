package com.itteki.ai.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 구조화 출력용 JSON Schema 조립 도우미. 모든 object는 additionalProperties=false, 모든 속성 required */
final class Schemas {

    private Schemas() {
    }

    static Map<String, Object> object(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        schema.put("additionalProperties", false);
        return schema;
    }

    static Map<String, Object> string(String description) {
        return Map.of("type", "string", "description", description);
    }

    static Map<String, Object> bool(String description) {
        return Map.of("type", "boolean", "description", description);
    }

    static Map<String, Object> array(Map<String, Object> items, String description) {
        return Map.of("type", "array", "items", items, "description", description);
    }

    static Map<String, Object> integer() {
        return Map.of("type", "integer");
    }

    /**
     * 외부에서 온 문자열(사용자 입력·게시글·문서)을 프롬프트에 넣기 전에 반드시 거친다 (프롬프트 인젝션 완화).
     * 특정 태그 이름을 찾아 바꾸면 대소문자·공백·다른 태그로 우회되므로, 꺾쇠를 전부 전각 문자로 바꿔
     * 태그를 만들 재료 자체를 없앤다. 저장하는 원문은 바꾸지 않고 프롬프트에 넣는 사본만 바꾼다.
     */
    static String untrusted(String input) {
        return input == null ? "" : input.replace('<', '＜').replace('>', '＞');
    }

    /** 태그 속성값용: 따옴표로 속성을 빠져나가거나 줄을 바꾸지 못하게 한다 */
    static String attribute(String input) {
        return untrusted(input).replace('"', '\'').replaceAll("\\R", " ");
    }
}
