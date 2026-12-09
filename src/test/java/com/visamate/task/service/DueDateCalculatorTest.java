package com.visamate.task.service;

import com.visamate.visa.entity.BaseDates;
import com.visamate.visa.entity.BaseDateType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DueDateCalculatorTest {

    private final DueDateCalculator calculator = new DueDateCalculator();

    private final BaseDates dates = new BaseDates(
            LocalDate.of(2027, 3, 1),   // 출국일
            LocalDate.of(2027, 3, 1),   // 입국일
            null,                       // 전입일 미정
            LocalDate.of(2028, 3, 1),   // 재류기간 만료일
            LocalDate.of(2027, 4, 1)    // 입사일
    );

    @Test
    @DisplayName("출국 30일 전 마감")
    void beforeDeparture() {
        assertThat(calculator.calculate(BaseDateType.DEPARTURE, -30, dates))
                .isEqualTo(LocalDate.of(2027, 1, 30));
    }

    @Test
    @DisplayName("입국 후 14일 이내 마감 (월 경계)")
    void afterEntry() {
        assertThat(calculator.calculate(BaseDateType.ENTRY, 14, dates))
                .isEqualTo(LocalDate.of(2027, 3, 15));
    }

    @Test
    @DisplayName("offset 0이면 기준일 당일")
    void sameDay() {
        assertThat(calculator.calculate(BaseDateType.DEPARTURE, 0, dates))
                .isEqualTo(LocalDate.of(2027, 3, 1));
    }

    @Test
    @DisplayName("기준일이 없으면 마감일은 null(미정)")
    void missingBaseDate() {
        assertThat(calculator.calculate(BaseDateType.MOVE_IN, 14, dates)).isNull();
    }

    @Test
    @DisplayName("재류기간 만료 90일 전 (갱신 신청 시작) — 윤년 2월을 거슬러 올라가는 계산")
    void beforeResidenceExpiry() {
        assertThat(calculator.calculate(BaseDateType.RESIDENCE_EXPIRY, -90, dates))
                .isEqualTo(LocalDate.of(2027, 12, 2));
    }

    @Test
    @DisplayName("윤년 2월 29일을 지나는 계산")
    void leapYear() {
        BaseDates leap = new BaseDates(LocalDate.of(2028, 3, 1), null, null, null, null);
        assertThat(calculator.calculate(BaseDateType.DEPARTURE, -1, leap))
                .isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    @DisplayName("입사일 기준: 입사 14일 후·입사 60일 전·입사 당일, 입사일 미정이면 null")
    void startDate() {
        assertThat(calculator.calculate(BaseDateType.START_DATE, 14, dates)).isEqualTo(LocalDate.of(2027, 4, 15));
        assertThat(calculator.calculate(BaseDateType.START_DATE, -60, dates)).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(calculator.calculate(BaseDateType.START_DATE, 0, dates)).isEqualTo(LocalDate.of(2027, 4, 1));
        assertThat(calculator.calculate(BaseDateType.START_DATE, 7, BaseDates.empty())).isNull();
    }
}
