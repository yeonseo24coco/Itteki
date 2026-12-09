package com.visamate.visa.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record UserVisaCreateRequest(

        @NotNull(message = "비자 종류를 선택해 주세요.")
        Long visaTypeId,

        /** 없으면 기준일 전부 미정 */
        @Valid
        BaseDatesRequest baseDates
) {
}
