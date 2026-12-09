package com.visamate.admin.dto;

import com.visamate.admin.entity.AdminAuditLog;
import com.visamate.admin.entity.AuditAction;
import com.visamate.admin.entity.AuditTargetType;

import java.time.LocalDateTime;
import java.util.List;

public record AuditLogResponse(Long id, String adminNickname, AuditAction action, AuditTargetType targetType,
                               Long targetId, String summary, LocalDateTime createdAt) {

    public static AuditLogResponse from(AdminAuditLog log) {
        return new AuditLogResponse(log.getId(), log.getAdmin().getNickname(), log.getAction(), log.getTargetType(),
                log.getTargetId(), log.getSummary(), log.getCreatedAt());
    }

    public record Page(List<AuditLogResponse> items, boolean hasNext) {
    }
}
