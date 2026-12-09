package com.visamate.document.service;

import com.visamate.document.entity.DocumentStatus;

import java.time.LocalDate;

/**
 * 서류 유효기간 판정 (순수 로직). 만료일 = 발급일 + validityDays, 만료일 당일까지 유효.
 * "오늘"은 호출 측이 주입된 Clock에서 구해 넘긴다.
 */
public final class DocumentValidityChecker {

    private DocumentValidityChecker() {
    }

    public record Result(DocumentValidity validity, LocalDate expiresOn, String message) {
    }

    /**
     * 만료일 = 발급일 + validityDays (만료일 당일까지 유효). 둘 중 하나라도 없으면 null.
     */
    public static LocalDate expiresOn(Integer validityDays, LocalDate issuedDate) {
        if (validityDays == null || issuedDate == null) {
            return null;
        }
        return issuedDate.plusDays(validityDays);
    }

    /**
     * @param validityDays 서류 템플릿의 유효 일수 (null = 유효기간 없음)
     * @param status       서류 상태
     * @param issuedDate   발급일 (null = 미입력)
     * @param dueDate      소속 할 일의 마감일 (null = 미정)
     * @param today        오늘
     */
    public static Result check(Integer validityDays, DocumentStatus status, LocalDate issuedDate,
                               LocalDate dueDate, LocalDate today) {
        if (status == DocumentStatus.SUBMITTED || validityDays == null) {
            return new Result(DocumentValidity.NONE, null, null);
        }
        if (issuedDate == null) {
            return new Result(DocumentValidity.UNKNOWN, null, "발급일을 입력하면 유효기간을 확인할 수 있어요");
        }
        LocalDate expiresOn = expiresOn(validityDays, issuedDate);
        if (today.isAfter(expiresOn)) {
            return new Result(DocumentValidity.EXPIRED, expiresOn,
                    "유효기간이 지났어요 (" + expiresOn + " 만료). 다시 발급받아야 해요");
        }
        if (dueDate != null && dueDate.isAfter(expiresOn)) {
            return new Result(DocumentValidity.EXPIRES_BEFORE_DUE, expiresOn,
                    "마감일 전에 유효기간이 끝나요 (" + expiresOn + " 만료)");
        }
        return new Result(DocumentValidity.OK, expiresOn, expiresOn + "까지 유효");
    }
}
