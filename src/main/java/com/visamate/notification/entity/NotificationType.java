package com.visamate.notification.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.EnumSet;
import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum NotificationType {
    DUE_IN_7_DAYS("마감 7일 전"),
    DUE_TOMORROW("내일 마감"),
    OVERDUE("마감 지남"),
    DOCUMENT_EXPIRING("유효기간 임박");

    /** 할 일 마감 알림 (할 일 완료·마감일 변경 시 정리 대상) */
    public static final Set<NotificationType> TASK_DUE = EnumSet.of(DUE_IN_7_DAYS, DUE_TOMORROW, OVERDUE);

    private final String label;
}
