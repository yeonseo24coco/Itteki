package com.visamate.ai.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum WritingType {
    REASON_LETTER("이유서"),
    ACTIVITY_PLAN("계획서");

    private final String label;
}
