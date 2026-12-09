package com.visamate.document.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DocumentStatus {
    NOT_READY("미준비"),
    READY("준비 완료"),
    SUBMITTED("제출 완료");

    private final String label;
}
