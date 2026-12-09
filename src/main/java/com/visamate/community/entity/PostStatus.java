package com.visamate.community.entity;

public enum PostStatus {
    ACTIVE,
    /** 신고 누적·관리자 조치로 숨김 */
    HIDDEN,
    /** 작성자 삭제 (소프트 삭제) */
    DELETED
}
