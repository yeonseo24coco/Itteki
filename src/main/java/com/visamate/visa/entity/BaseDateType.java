package com.visamate.visa.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 할 일 마감일의 기준. 마감일 = 기준일 + TaskTemplate.offsetDays.
 * 비자 종류와 무관하게 공통으로 쓰는 기준일만 둔다.
 */
@Getter
@RequiredArgsConstructor
public enum BaseDateType {
    DEPARTURE("출국일"),
    ENTRY("입국일"),
    MOVE_IN("전입일"),
    /** 입사일(근무 시작일). 취업 비자의 입사 전후 할 일의 기준 */
    START_DATE("입사일"),
    /** 재류카드의 재류기간 만료일. 갱신·변경 신청 기한의 기준 (워홀은 갱신 불가라 쓰지 않는다) */
    RESIDENCE_EXPIRY("재류기간 만료일");

    private final String label;
}
