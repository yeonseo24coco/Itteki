package com.visamate.notification.entity;

import com.visamate.document.entity.UserDocument;
import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.task.entity.UserTask;
import com.visamate.user.entity.User;
import com.visamate.visa.entity.UserVisa;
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
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * 사용자 알림 한 건. NotificationGenerator가 매일(및 일정 변경 시) 만든다.
 *
 * - 같은 사건의 중복 생성은 (channel, dedupKey) 유니크로 막는다. 예: TASK:12:D7:2027-01-08
 * - userVisa/userTask/userDocument는 화면 이동용 링크다. 서류는 프로필 동기화로 삭제될 수 있으므로
 *   삭제 직전 이벤트(DocumentsRemovingEvent)로 unlinkDocument()를 호출해 링크만 끊는다 (알림 이력은 남김).
 *   할 일·서류 FK는 DB에도 ON DELETE SET NULL을 걸어 다른 삭제 경로의 안전망으로 둔다.
 * - 메일 채널을 붙일 때는 발송 상태(sent_at 등)를 이 테이블에 컬럼으로 추가하거나 발송 이력 테이블을 따로 둔다.
 */
@Entity
@Table(
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_channel_dedup",
                columnNames = {"channel", "dedup_key"}),
        indexes = {
                @Index(name = "idx_notification_user_read", columnList = "user_id, read_at"),
                @Index(name = "idx_notification_user_created", columnList = "user_id, created_at")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationChannel channel;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    /** 이동 링크용 비자 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_visa_id")
    private UserVisa userVisa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_task_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private UserTask userTask;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_document_id")
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private UserDocument userDocument;

    /** null = 안 읽음 */
    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "dedup_key", nullable = false, length = 100)
    private String dedupKey;

    public static Notification inApp(User user, NotificationType type, String title, String message,
                                     UserVisa userVisa, UserTask userTask, UserDocument userDocument,
                                     String dedupKey) {
        Notification notification = new Notification();
        notification.user = user;
        notification.type = type;
        notification.channel = NotificationChannel.IN_APP;
        notification.title = title;
        notification.message = message;
        notification.userVisa = userVisa;
        notification.userTask = userTask;
        notification.userDocument = userDocument;
        notification.dedupKey = dedupKey;
        return notification;
    }

    /** 이미 읽었으면 처음 읽은 시각을 유지한다. */
    public void markRead(LocalDateTime now) {
        if (readAt == null) {
            this.readAt = now;
        }
    }

    /** 연결 서류가 삭제될 때 링크만 끊는다 (알림 자체와 할 일·비자 링크는 유지) */
    public void unlinkDocument() {
        this.userDocument = null;
    }

    public boolean isRead() {
        return readAt != null;
    }
}
