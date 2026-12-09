package com.visamate.community.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportReason {
    SPAM("스팸·광고"),
    ABUSE("욕설·비방"),
    ADULT("음란물"),
    FALSE_INFO("잘못된 비자 정보"),
    ETC("기타");

    private final String label;
}
