package com.visamate.visa.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UserVisaStatus {
    PREPARING("신청 준비"),
    APPLIED("신청 완료"),
    APPROVED("발급"),
    REJECTED("불허"),
    IN_JAPAN("체류 중"),
    RETURNED("귀국");

    private final String label;
}
