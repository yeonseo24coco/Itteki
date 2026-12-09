package com.visamate.visa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VisaTypeCreateRequest(

        @NotNull(message = "국가를 선택해 주세요.")
        Long countryId,

        @NotBlank(message = "코드를 입력해 주세요.")
        @Size(max = 50, message = "코드는 50자 이하로 입력해 주세요.")
        @Pattern(regexp = "^[A-Z0-9_]*$", message = "코드는 영문 대문자·숫자·밑줄(_)만 쓸 수 있습니다.")
        String code,

        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(max = 100, message = "이름은 100자 이하로 입력해 주세요.")
        String name,

        @Size(max = 1000, message = "설명은 1000자 이하로 입력해 주세요.")
        String description,

        int sortOrder
) {
    public VisaTypeCreateRequest {
        code = code == null ? null : code.strip();
        name = name == null ? null : name.strip();
        description = description == null || description.isBlank() ? null : description.strip();
    }
}
