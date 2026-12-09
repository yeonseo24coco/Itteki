package com.visamate.ai.dto;

/** cached=true면 DB 캐시에서 돌려준 것 (LLM 호출·한도 차감 없음) */
public record PhraseGenerateResponse(String japanese, String reading, String korean, String note,
                                     boolean cached, long remaining) {
}
