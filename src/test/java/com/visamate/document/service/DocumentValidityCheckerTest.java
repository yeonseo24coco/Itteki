package com.visamate.document.service;

import com.visamate.document.entity.DocumentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentValidityCheckerTest {

    private static final LocalDate ISSUED = LocalDate.of(2027, 1, 1);
    /** 발급일 + 30일 */
    private static final LocalDate EXPIRES = LocalDate.of(2027, 1, 31);

    private DocumentValidityChecker.Result check(Integer days, DocumentStatus status, LocalDate issued,
                                                 LocalDate due, LocalDate today) {
        return DocumentValidityChecker.check(days, status, issued, due, today);
    }

    @Test
    @DisplayName("유효기간 없는 서류 → NONE")
    void noValidity() {
        var result = check(null, DocumentStatus.READY, ISSUED, null, ISSUED);
        assertThat(result.validity()).isEqualTo(DocumentValidity.NONE);
        assertThat(result.expiresOn()).isNull();
        assertThat(result.message()).isNull();
    }

    @Test
    @DisplayName("제출 완료 서류는 만료됐어도 NONE")
    void submitted() {
        var result = check(30, DocumentStatus.SUBMITTED, ISSUED, null, EXPIRES.plusDays(10));
        assertThat(result.validity()).isEqualTo(DocumentValidity.NONE);
        assertThat(result.message()).isNull();
    }

    @Test
    @DisplayName("발급일 미입력 → UNKNOWN")
    void unknown() {
        var result = check(30, DocumentStatus.NOT_READY, null, null, ISSUED);
        assertThat(result.validity()).isEqualTo(DocumentValidity.UNKNOWN);
        assertThat(result.expiresOn()).isNull();
        assertThat(result.message()).isEqualTo("발급일을 입력하면 유효기간을 확인할 수 있어요");
    }

    @Test
    @DisplayName("만료 당일까지 OK, 다음날 EXPIRED")
    void expiryBoundary() {
        var onDay = check(30, DocumentStatus.READY, ISSUED, null, EXPIRES);
        assertThat(onDay.validity()).isEqualTo(DocumentValidity.OK);
        assertThat(onDay.expiresOn()).isEqualTo(EXPIRES);
        assertThat(onDay.message()).isEqualTo("2027-01-31까지 유효");

        var nextDay = check(30, DocumentStatus.READY, ISSUED, null, EXPIRES.plusDays(1));
        assertThat(nextDay.validity()).isEqualTo(DocumentValidity.EXPIRED);
        assertThat(nextDay.message()).isEqualTo("유효기간이 지났어요 (2027-01-31 만료). 다시 발급받아야 해요");
    }

    @Test
    @DisplayName("마감일이 만료일과 같으면 OK, 하루 뒤면 EXPIRES_BEFORE_DUE")
    void dueBoundary() {
        assertThat(check(30, DocumentStatus.READY, ISSUED, EXPIRES, ISSUED).validity())
                .isEqualTo(DocumentValidity.OK);

        var result = check(30, DocumentStatus.READY, ISSUED, EXPIRES.plusDays(1), ISSUED);
        assertThat(result.validity()).isEqualTo(DocumentValidity.EXPIRES_BEFORE_DUE);
        assertThat(result.expiresOn()).isEqualTo(EXPIRES);
        assertThat(result.message()).isEqualTo("마감일 전에 유효기간이 끝나요 (2027-01-31 만료)");
    }

    @Test
    @DisplayName("이미 만료됐으면 마감일과 관계없이 EXPIRED가 우선")
    void expiredWinsOverDue() {
        var result = check(30, DocumentStatus.READY, ISSUED, EXPIRES.plusDays(30), EXPIRES.plusDays(1));
        assertThat(result.validity()).isEqualTo(DocumentValidity.EXPIRED);
    }

    @Test
    @DisplayName("마감일 미정이면 만료 전에는 OK")
    void noDueDate() {
        assertThat(check(30, DocumentStatus.NOT_READY, ISSUED, null, ISSUED).validity())
                .isEqualTo(DocumentValidity.OK);
    }
}
