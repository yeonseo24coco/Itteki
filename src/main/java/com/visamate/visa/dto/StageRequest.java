package com.visamate.visa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StageRequest(

        @NotBlank(message = "단계 이름을 입력해 주세요.")
        @Size(max = 50, message = "단계 이름은 50자 이하로 입력해 주세요.")
        String name,

        int sortOrder
) {
    public StageRequest {
        name = name == null ? null : name.strip();
    }
}
