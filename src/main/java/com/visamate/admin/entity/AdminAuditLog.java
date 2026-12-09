package com.visamate.admin.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 관리자 변경 이력. 규칙·공식 문서를 바꾸거나 반영할 때마다 한 줄 남긴다 (수정·삭제하지 않는다).
 * summary에는 바뀐 필드를 "title: A → B" 형태로 적고, 본문 같은 긴 값은 길이만 적는다. 비밀번호·토큰은 기록하지 않는다.
 * 대상은 (targetType, targetId)로 가리킨다 — 대상이 삭제돼도 이력은 남는다.
 */
@Entity
@Table(name = "admin_audit_log", indexes = @Index(name = "idx_audit_target_created", columnList = "target_type, created_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAuditLog extends BaseTimeEntity {

    public static final int MAX_SUMMARY_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id")
    private User admin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 30)
    private AuditTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(nullable = false, length = MAX_SUMMARY_LENGTH)
    private String summary;

    public static AdminAuditLog create(User admin, AuditAction action, AuditTargetType targetType, Long targetId,
                                       String summary) {
        AdminAuditLog log = new AdminAuditLog();
        log.admin = admin;
        log.action = action;
        log.targetType = targetType;
        log.targetId = targetId;
        log.summary = summary.length() <= MAX_SUMMARY_LENGTH ? summary : summary.substring(0, MAX_SUMMARY_LENGTH - 1) + "…";
        return log;
    }
}
