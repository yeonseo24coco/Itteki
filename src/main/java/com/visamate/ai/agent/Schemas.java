package com.visamate.ai.agent;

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

    /** 사용자 입력이 우리가 감싼 태그를 닫지 못하게 한다 (프롬프트 인젝션 완화) */
    static String neutralize(String input, String tag) {
        return input == null ? "" : input.replace("</" + tag, "< /" + tag).replace("<" + tag, "< " + tag);
    }
}
