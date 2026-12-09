package com.visamate.document.service;

/**
 * 서류 유효기간 판정 결과. 저장하지 않고 조회 시점(오늘)마다 DocumentValidityChecker가 계산한다.
 */
public enum DocumentValidity {
    /** 유효기간이 없는 서류이거나 이미 제출함 */
    NONE,
    /** 유효기간은 있지만 발급일을 몰라 판정 불가 */
    UNKNOWN,
    OK,
    /** 지금은 유효하지만 할 일 마감일 전에 만료됨 */
    EXPIRES_BEFORE_DUE,
    EXPIRED
}
