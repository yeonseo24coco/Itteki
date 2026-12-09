package com.visamate.notification.repository;

import com.visamate.notification.entity.Notification;
import com.visamate.notification.entity.NotificationChannel;
import com.visamate.notification.entity.NotificationType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** 알림함 목록 (최신순은 Pageable의 Sort로). Slice라 COUNT 쿼리가 나가지 않는다 */
    Slice<Notification> findByUserIdAndChannel(Long userId, NotificationChannel channel, Pageable pageable);

    long countByUserIdAndChannelAndReadAtIsNull(Long userId, NotificationChannel channel);

    Optional<Notification> findByIdAndUserIdAndChannel(Long id, Long userId, NotificationChannel channel);

    /** 서류 삭제 직전 링크를 끊을 알림 (엔티티로 읽어 변경 감지로 update — 영속성 컨텍스트와 어긋나지 않게) */
    List<Notification> findByUserDocumentIdIn(Collection<Long> documentIds);

    /** 생성기: 후보 중 이미 만든 dedupKey (미리 걸러 유니크 위반 없이 건너뛴다) */
    @Query("""
            select n.dedupKey from Notification n
            where n.channel = :channel and n.dedupKey in :keys
            """)
    List<String> findExistingDedupKeys(@Param("channel") NotificationChannel channel,
                                       @Param("keys") Collection<String> keys);

    /** 모두 읽음 (벌크 update). 요청 단위 트랜잭션이라 실행 후 컨텍스트를 비운다 */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Notification n set n.readAt = :now
            where n.user.id = :userId and n.channel = :channel and n.readAt is null
            """)
    int markAllRead(@Param("userId") Long userId, @Param("channel") NotificationChannel channel,
                    @Param("now") LocalDateTime now);

    /**
     * 할 일 완료·마감일 변경 시 안 읽은 알림 정리 (벌크 delete, 읽은 건 남김).
     * 호출 측 트랜잭션(할 일 상태 변경·비자 수정)의 엔티티가 detach되지 않도록 컨텍스트는 비우지 않고,
     * 대기 중인 변경(읽음 표시 등)은 먼저 flush한다.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            delete from Notification n
            where n.userTask.id in :taskIds and n.type in :types and n.readAt is null
            """)
    int deleteUnreadByTaskIds(@Param("taskIds") Collection<Long> taskIds,
                              @Param("types") Collection<NotificationType> types);

    /** 서류 상태·발급일 변경 시 안 읽은 알림 정리 (벌크 delete, 읽은 건 남김) */
    @Modifying(flushAutomatically = true)
    @Query("""
            delete from Notification n
            where n.userDocument.id in :documentIds and n.type in :types and n.readAt is null
            """)
    int deleteUnreadByDocumentIds(@Param("documentIds") Collection<Long> documentIds,
                                  @Param("types") Collection<NotificationType> types);
}
