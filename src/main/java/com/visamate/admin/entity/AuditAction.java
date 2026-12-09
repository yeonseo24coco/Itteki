package com.visamate.admin.entity;

public enum AuditAction {
    CREATE,
    UPDATE,
    ACTIVATE,
    DEACTIVATE,
    DELETE,
    /** 규칙 변경의 기존 사용자 수동 반영 */
    APPLY
}
