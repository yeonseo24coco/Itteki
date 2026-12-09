package com.visamate.document.repository;

import com.visamate.document.entity.DocumentStatus;
import com.visamate.document.entity.UserDocument;
import com.visamate.task.entity.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserDocumentRepository extends JpaRepository<UserDocument, Long> {

    /** 소유자 검증을 겸한 단건 조회 (서류 → 할 일 → 내 비자 → 사용자). 남의 서류면 empty */
    @Query("""
            select d from UserDocument d
            join fetch d.documentTemplate
            join fetch d.userTask t
            where d.id = :id and t.userVisa.user.id = :userId
            """)
    Optional<UserDocument> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * 알림 생성기: 발급일이 후보 중 하나인 특정 상태 서류 (유효기간 있는 템플릿, 소속 할 일 미완료).
     * 서류 + 템플릿 + 할 일 + 비자 + 사용자를 쿼리 1번으로. 만료일 정확 일치는 호출 측이 다시 확인한다.
     * userVisaId가 null이면 전체 사용자.
     */
    @Query("""
            select d from UserDocument d
            join fetch d.documentTemplate dt
            join fetch d.userTask t
            join fetch t.userVisa v
            join fetch v.user
            where d.status = :status and dt.validityDays is not null and d.issuedDate in :issuedDates
              and t.status not in :closedTasks
              and (:userVisaId is null or v.id = :userVisaId)
            """)
    List<UserDocument> findWithValidityIssuedOn(@Param("status") DocumentStatus status,
                                                @Param("issuedDates") Collection<LocalDate> issuedDates,
                                                @Param("userVisaId") Long userVisaId,
                                                @Param("closedTasks") Collection<TaskStatus> closedTasks);
}
