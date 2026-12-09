package com.visamate.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/ai/qna */
public record QnaRequest(
        @NotBlank(message = "질문을 입력해 주세요.")
        @Size(max = 500, message = "질문은 500자 이하로 입력해 주세요.")
        String question,
        /** 지정하면 그 비자 종류 문서 + 공통 문서, 없으면 내 모든 비자 종류 + 공통 */
        Long userVisaId
) {
}
