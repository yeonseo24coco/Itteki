package com.visamate.visa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 코드·국가는 바꿀 수 없다 (사용자 데이터가 참조). 요청에 code·countryId가 와도 무시한다 */
public record VisaTypeUpdateRequest(

        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(max = 100, message = "이름은 100자 이하로 입력해 주세요.")
        String name,

        @Size(max = 1000, message = "설명은 1000자 이하로 입력해 주세요.")
        String description,

        int sortOrder
) {
    public VisaTypeUpdateRequest {
        name = name == null ? null : name.strip();
        description = description == null || description.isBlank() ? null : description.strip();
    }
}
