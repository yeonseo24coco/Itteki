package com.visamate.notification.dto;

import com.visamate.notification.entity.Notification;
import com.visamate.notification.entity.NotificationType;

import java.time.LocalDateTime;

/**
 * 연결 엔티티는 LAZY 프록시의 id만 읽으므로 추가 쿼리가 나가지 않는다.
 * taskId·documentId는 할 일·서류가 삭제되면 null이 된다 (FK ON DELETE SET NULL).
 */
public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String message,
        LocalDateTime createdAt,
        boolean read,
        Long userVisaId,
        Long taskId,
        Long documentId
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType(),
                n.getTitle(),
                n.getMessage(),
                n.getCreatedAt(),
                n.isRead(),
                n.getUserVisa() == null ? null : n.getUserVisa().getId(),
                n.getUserTask() == null ? null : n.getUserTask().getId(),
                n.getUserDocument() == null ? null : n.getUserDocument().getId());
    }
}
