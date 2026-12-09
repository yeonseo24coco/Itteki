package com.visamate.community.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PostCategory {
    FREE("자유"),
    QNA("질문"),
    REVIEW("후기"),
    HOUSING("집·셰어하우스"),
    JOB("일자리");

    private final String label;
}
