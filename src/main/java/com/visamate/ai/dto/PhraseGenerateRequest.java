package com.visamate.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/ai/phrases */
public record PhraseGenerateRequest(
        @NotBlank(message = "상황을 입력해 주세요.")
        @Size(max = 200, message = "상황은 200자 이하로 입력해 주세요.")
        String situation
) {
}
