package com.itteki.notification.controller;

import com.itteki.global.response.ApiResponse;
import com.itteki.notification.dto.NotificationListResponse;
import com.itteki.notification.dto.NotificationResponse;
import com.itteki.notification.dto.ReadAllResponse;
import com.itteki.notification.dto.UnreadCountResponse;
import com.itteki.notification.service.NotificationService;
import com.itteki.user.service.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationApiController {

    private final NotificationService notificationService;

    /** 알림함: GET /api/notifications?page=0&size=20 (최신순) */
    @GetMapping
    public ApiResponse<NotificationListResponse> list(@AuthenticationPrincipal LoginUser loginUser,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(notificationService.getList(loginUser.getId(), page, size));
    }

    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountResponse> unreadCount(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(notificationService.getUnreadCount(loginUser.getId()));
    }

    @PatchMapping("/read-all")
    public ApiResponse<ReadAllResponse> readAll(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(notificationService.markAllRead(loginUser.getId()));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<NotificationResponse> read(@AuthenticationPrincipal LoginUser loginUser,
                                                  @PathVariable Long id) {
        return ApiResponse.ok(notificationService.markRead(loginUser.getId(), id));
    }
}
