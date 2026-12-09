package com.visamate.visa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * UserVisa의 기준일 묶음 (임베디드 값 타입). 아직 정하지 않은 날짜는 null.
 * 불변 객체로 두고, 바꿀 때는 새 BaseDates로 통째로 교체한다.
 */
@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class BaseDates {

    @Column(name = "departure_date")
    private LocalDate departureDate;

    @Column(name = "entry_date")
    private LocalDate entryDate;

    @Column(name = "move_in_date")
    private LocalDate moveInDate;

    @Column(name = "residence_expiry_date")
    private LocalDate residenceExpiryDate;

    @Column(name = "start_date")
    private LocalDate startDate;

    public static BaseDates empty() {
        return new BaseDates(null, null, null, null, null);
    }

    public LocalDate get(BaseDateType type) {
        return switch (type) {
            case DEPARTURE -> departureDate;
            case ENTRY -> entryDate;
            case MOVE_IN -> moveInDate;
            case START_DATE -> startDate;
            case RESIDENCE_EXPIRY -> residenceExpiryDate;
        };
    }
}
