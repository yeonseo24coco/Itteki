package com.visamate.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** PUT /api/ai/writings/{id} */
public record WritingUpdateRequest(
        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 5000, message = "글은 5000자 이하로 입력해 주세요.")
        String content
) {
}
