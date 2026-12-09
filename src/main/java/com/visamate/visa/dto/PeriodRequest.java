package com.visamate.visa.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PeriodRequest(

        @Min(value = 2000, message = "연도는 2000~2100 사이로 입력해 주세요.")
        @Max(value = 2100, message = "연도는 2000~2100 사이로 입력해 주세요.")
        int applicationYear,

        @Min(value = 1, message = "회차는 1~99 사이로 입력해 주세요.")
        @Max(value = 99, message = "회차는 1~99 사이로 입력해 주세요.")
        int roundNo,

        @NotNull(message = "시작일을 입력해 주세요.")
        LocalDate startDate,

        @NotNull(message = "종료일을 입력해 주세요.")
        LocalDate endDate,

        @Size(max = 500, message = "메모는 500자 이하로 입력해 주세요.")
        String note
) {
    public PeriodRequest {
        note = note == null || note.isBlank() ? null : note.strip();
    }

    @JsonIgnore
    @AssertTrue(message = "시작일은 종료일보다 늦을 수 없습니다.")
    public boolean isOrdered() {
        return startDate == null || endDate == null || !startDate.isAfter(endDate);
    }
}
