package com.visamate.notification.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.notification.dto.NotificationListResponse;
import com.visamate.notification.dto.NotificationResponse;
import com.visamate.notification.dto.ReadAllResponse;
import com.visamate.notification.dto.UnreadCountResponse;
import com.visamate.notification.entity.Notification;
import com.visamate.notification.entity.NotificationChannel;
import com.visamate.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 홈페이지 알림함 (IN_APP 채널만).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    static final int MAX_PAGE_SIZE = 50;
    private static final NotificationChannel CHANNEL = NotificationChannel.IN_APP;
    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final NotificationRepository notificationRepository;
    private final Clock clock;

    public NotificationListResponse getList(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                LATEST_FIRST);
        Slice<Notification> slice = notificationRepository.findByUserIdAndChannel(userId, CHANNEL, pageable);
        return new NotificationListResponse(
                slice.getContent().stream().map(NotificationResponse::from).toList(),
                countUnread(userId),
                slice.hasNext());
    }

    public UnreadCountResponse getUnreadCount(Long userId) {
        return new UnreadCountResponse(countUnread(userId));
    }

    /** 남의 알림·없는 알림은 404. 이미 읽었으면 그대로 돌려준다 */
    @Transactional
    public NotificationResponse markRead(Long userId, Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserIdAndChannel(notificationId, userId, CHANNEL)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND));
        notification.markRead(LocalDateTime.now(clock));
        return NotificationResponse.from(notification);
    }

    @Transactional
    public ReadAllResponse markAllRead(Long userId) {
        return new ReadAllResponse(notificationRepository.markAllRead(userId, CHANNEL, LocalDateTime.now(clock)));
    }

    private long countUnread(Long userId) {
        return notificationRepository.countByUserIdAndChannelAndReadAtIsNull(userId, CHANNEL);
    }
}
