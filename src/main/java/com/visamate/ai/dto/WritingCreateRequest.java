package com.visamate.ai.dto;

import com.visamate.ai.entity.WritingType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /api/ai/writings */
public record WritingCreateRequest(
        @NotNull(message = "글 종류를 선택해 주세요.")
        WritingType writingType,
        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 5000, message = "글은 5000자 이하로 입력해 주세요.")
        String content,
        Long userVisaId
) {
}
