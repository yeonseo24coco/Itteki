package com.visamate.notification.service;

import com.visamate.document.service.DocumentStatusChangedEvent;
import com.visamate.notification.entity.NotificationType;
import com.visamate.notification.repository.NotificationRepository;
import com.visamate.notification.entity.Notification;
import com.visamate.task.service.DocumentsRemovingEvent;
import com.visamate.task.service.TaskClosedEvent;
import com.visamate.task.service.TaskScheduleChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * task·document 모듈이 발행한 이벤트로 알림을 정리·생성한다.
 * notification이 task·document 엔티티를 참조하므로 반대 방향 호출은 순환이 된다 → 이벤트로만 연결한다.
 * 동기 @EventListener라 발행한 쪽(할 일 상태 변경, 비자 등록 등)과 같은 트랜잭션에서 실행된다.
 *
 * 정리는 "안 읽은" 알림만 지운다. 이미 읽은 알림은 사용자가 본 이력이라 남긴다.
 */
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private static final Set<NotificationType> DOCUMENT_TYPES = Set.of(NotificationType.DOCUMENT_EXPIRING);

    private final NotificationRepository notificationRepository;
    private final NotificationGenerator notificationGenerator;

    /** 비자 등록·기준일 변경·할 일 다시 열기: 옛 마감일 알림 정리 후 그 비자의 오늘 분 생성 */
    @EventListener
    @Transactional
    public void onTaskScheduleChanged(TaskScheduleChangedEvent event) {
        if (!event.rescheduledTaskIds().isEmpty()) {
            notificationRepository.deleteUnreadByTaskIds(event.rescheduledTaskIds(), NotificationType.TASK_DUE);
        }
        notificationGenerator.generateForUserVisa(event.userVisaId());
    }

    /** 할 일 완료·건너뜀: 안 읽은 마감 알림 정리 */
    @EventListener
    @Transactional
    public void onTaskClosed(TaskClosedEvent event) {
        notificationRepository.deleteUnreadByTaskIds(List.of(event.taskId()), NotificationType.TASK_DUE);
    }

    /** 서류 상태·발급일 변경: 안 읽은 유효기간 알림 정리 후 오늘 분 다시 생성 (오늘이 만료 7일 전이면 바로 생성) */
    @EventListener
    @Transactional
    public void onDocumentStatusChanged(DocumentStatusChangedEvent event) {
        notificationRepository.deleteUnreadByDocumentIds(List.of(event.documentId()), DOCUMENT_TYPES);
        notificationGenerator.generateForUserVisa(event.userVisaId());
    }

    /** 프로필 동기화로 서류가 지워지기 직전: 알림은 남기고 서류 링크만 끊는다 */
    @EventListener
    @Transactional
    public void onDocumentsRemoving(DocumentsRemovingEvent event) {
        notificationRepository.findByUserDocumentIdIn(event.documentIds()).forEach(Notification::unlinkDocument);
    }
}
