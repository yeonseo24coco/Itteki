package com.visamate.task.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.visamate.visa.entity.BaseDateType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 할 일 템플릿 등록·수정 (관리자). 기준일 종류와 일수는 둘 다 있거나 둘 다 없어야 한다 */
public record TaskTemplateRequest(

        @NotNull(message = "단계를 선택해 주세요.")
        Long stageId,

        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 100, message = "제목은 100자 이하로 입력해 주세요.")
        String title,

        @Size(max = 2000, message = "설명은 2000자 이하로 입력해 주세요.")
        String description,

        BaseDateType baseDateType,

        @Min(value = -3650, message = "기준일로부터의 일수는 -3650~3650 사이로 입력해 주세요.")
        @Max(value = 3650, message = "기준일로부터의 일수는 -3650~3650 사이로 입력해 주세요.")
        Integer offsetDays,

        int sortOrder,

        /** 기한 규칙이 공식 근거가 있는 기한이면 true. 보내지 않으면 false(권장 일정) */
        Boolean dueRuleOfficial,

        @Size(max = 500, message = "출처 링크는 500자 이하로 입력해 주세요.")
        @Pattern(regexp = "^https?://\\S+$", message = "출처 링크는 http:// 또는 https://로 시작하는 주소여야 합니다.")
        String sourceUrl
) {
    public TaskTemplateRequest {
        title = title == null ? null : title.strip();
        description = description == null || description.isBlank() ? null : description.strip();
        sourceUrl = sourceUrl == null || sourceUrl.isBlank() ? null : sourceUrl.strip();
    }

    @JsonIgnore
    public boolean dueRuleOfficialOrDefault() {
        return Boolean.TRUE.equals(dueRuleOfficial);
    }

    @JsonIgnore
    @AssertTrue(message = "기준일 종류와 기준일로부터의 일수는 함께 입력하거나 함께 비워 주세요.")
    public boolean isDueRuleConsistent() {
        return (baseDateType == null) == (offsetDays == null);
    }
}
