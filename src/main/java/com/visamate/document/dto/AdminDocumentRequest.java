package com.visamate.document.dto;

import com.visamate.document.entity.ApplicantCondition;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 서류 템플릿 등록·수정 (관리자). applicantCondition을 비우면 ALL */
public record AdminDocumentRequest(

        @NotBlank(message = "서류 이름을 입력해 주세요.")
        @Size(max = 100, message = "서류 이름은 100자 이하로 입력해 주세요.")
        String name,

        @Size(max = 2000, message = "설명은 2000자 이하로 입력해 주세요.")
        String description,

        @Size(max = 100, message = "발급처는 100자 이하로 입력해 주세요.")
        String issuer,

        @Min(value = 1, message = "유효 일수는 1~3650 사이로 입력해 주세요.")
        @Max(value = 3650, message = "유효 일수는 1~3650 사이로 입력해 주세요.")
        Integer validityDays,

        @Size(max = 30, message = "양식 버전은 30자 이하로 입력해 주세요.")
        String formVersion,

        ApplicantCondition applicantCondition,

        boolean required,

        int sortOrder
) {
    public AdminDocumentRequest {
        name = name == null ? null : name.strip();
        description = blankToNull(description);
        issuer = blankToNull(issuer);
        formVersion = blankToNull(formVersion);
        applicantCondition = applicantCondition == null ? ApplicantCondition.ALL : applicantCondition;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
