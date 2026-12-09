package com.visamate.phrase.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PhraseCategory {
    CITY_HALL("구청·시청"),
    BANK("은행"),
    PHONE("휴대폰 개통"),
    HOUSING("집 구하기"),
    JOB("아르바이트·취업"),
    HOSPITAL("병원"),
    DAILY("일상");

    private final String label;
}
