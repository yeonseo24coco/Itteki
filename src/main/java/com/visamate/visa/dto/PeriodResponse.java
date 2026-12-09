package com.visamate.visa.dto;

import com.visamate.visa.entity.ApplicationPeriod;

import java.time.LocalDate;

public record PeriodResponse(Long id, int applicationYear, int roundNo, LocalDate startDate, LocalDate endDate,
                             String note) {

    public static PeriodResponse from(ApplicationPeriod period) {
        return new PeriodResponse(period.getId(), period.getApplicationYear(), period.getRoundNo(),
                period.getStartDate(), period.getEndDate(), period.getNote());
    }
}
