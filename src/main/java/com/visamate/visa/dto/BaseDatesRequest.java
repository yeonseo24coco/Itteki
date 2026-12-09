package com.visamate.visa.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.visamate.visa.entity.BaseDates;
import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;

/**
 * 기준일 입력. 모르는 날짜는 비워 둔다 (해당 할 일은 기한 미정).
 */
public record BaseDatesRequest(
        LocalDate departureDate,
        LocalDate entryDate,
        LocalDate moveInDate,
        LocalDate residenceExpiryDate,
        LocalDate startDate
) {

    public BaseDates toBaseDates() {
        return new BaseDates(departureDate, entryDate, moveInDate, residenceExpiryDate, startDate);
    }

    @JsonIgnore
    @AssertTrue(message = "날짜 순서가 올바르지 않습니다. (출국일 ≤ 입국일 ≤ 전입일, 입국일 ≤ 입사일, 입국일 < 재류기간 만료일)")
    public boolean isChronological() {
        return notBefore(entryDate, departureDate)
                && notBefore(moveInDate, entryDate)
                && notBefore(startDate, entryDate)
                && (residenceExpiryDate == null || entryDate == null || residenceExpiryDate.isAfter(entryDate));
    }

    private static boolean notBefore(LocalDate later, LocalDate earlier) {
        return later == null || earlier == null || !later.isBefore(earlier);
    }
}
