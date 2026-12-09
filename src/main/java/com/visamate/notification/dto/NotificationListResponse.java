package com.visamate.notification.dto;

import java.util.List;

public record NotificationListResponse(List<NotificationResponse> items, long unreadCount, boolean hasNext) {
}
