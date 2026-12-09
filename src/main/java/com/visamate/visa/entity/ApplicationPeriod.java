package com.visamate.visa.entity;

import com.visamate.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 연도·회차별 접수 기간. 매년 바뀌므로 코드가 아닌 DB로 관리한다.
 * (year/round는 DB 예약어라 applicationYear/roundNo로 둔다)
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_application_period_round",
        columnNames = {"visa_type_id", "application_year", "round_no"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApplicationPeriod extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visa_type_id")
    private VisaType visaType;

    @Column(name = "application_year", nullable = false)
    private int applicationYear;

    @Column(name = "round_no", nullable = false)
    private int roundNo;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Column(length = 500)
    private String note;

    public static ApplicationPeriod create(VisaType visaType, int applicationYear, int roundNo,
                                           LocalDate startDate, LocalDate endDate, String note) {
        ApplicationPeriod period = new ApplicationPeriod();
        period.visaType = visaType;
        period.applicationYear = applicationYear;
        period.roundNo = roundNo;
        period.startDate = startDate;
        period.endDate = endDate;
        period.note = note;
        return period;
    }

    public void update(int applicationYear, int roundNo, LocalDate startDate, LocalDate endDate, String note) {
        this.applicationYear = applicationYear;
        this.roundNo = roundNo;
        changePeriod(startDate, endDate, note);
    }

    public void changePeriod(LocalDate startDate, LocalDate endDate, String note) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.note = note;
    }

    public boolean isOpenOn(LocalDate date) {
        return !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
