package com.visamate.task.repository;

import com.visamate.task.entity.TaskStatus;
import com.visamate.task.entity.UserTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserTaskRepository extends JpaRepository<UserTask, Long> {

    /**
     * 타임라인 화면: 할 일 + 템플릿 + 단계 + 서류 + 서류 템플릿을 쿼리 한 번으로 가져온다 (N+1 방지).
     * 컬렉션(documents) fetch join은 하나만 가능하고, 페이징과 함께 쓰면 안 된다.
     */
    @Query("""
            select distinct t from UserTask t
            join fetch t.taskTemplate tt
            join fetch tt.stage s
            left join fetch t.documents d
            left join fetch d.documentTemplate
            where t.userVisa.id = :userVisaId
            order by s.sortOrder, tt.sortOrder
            """)
    List<UserTask> findTimeline(@Param("userVisaId") Long userVisaId);

    /** 소유자 검증을 겸한 단건 조회 (할 일 → 내 비자 → 사용자). 남의 할 일이면 empty */
    @Query("""
            select t from UserTask t
            join fetch t.taskTemplate
            where t.id = :id and t.userVisa.user.id = :userId
            """)
    Optional<UserTask> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    /** 기준일 변경 시 재계산 대상 (미완료 할 일) */
    @Query("""
            select t from UserTask t
            join fetch t.taskTemplate
            where t.userVisa.id = :userVisaId and t.status not in :closed
            """)
    List<UserTask> findOpenByUserVisaId(@Param("userVisaId") Long userVisaId,
                                       @Param("closed") Collection<TaskStatus> closed);

    /**
     * 알림 생성기: 마감일이 주어진 날짜 중 하나인 미완료 할 일 + 비자 + 사용자 + 비자 종류 + 국가 + 템플릿 (쿼리 1번).
     * userVisaId가 null이면 전체 사용자.
     */
    @Query("""
            select t from UserTask t
            join fetch t.userVisa v
            join fetch v.user
            join fetch v.visaType vt
            join fetch vt.country
            join fetch t.taskTemplate
            where t.status not in :closed and t.dueDate in :dueDates
              and (:userVisaId is null or v.id = :userVisaId)
            """)
    List<UserTask> findOpenDueOn(@Param("dueDates") Collection<LocalDate> dueDates,
                                 @Param("userVisaId") Long userVisaId,
                                 @Param("closed") Collection<TaskStatus> closed);

    /** 관리자: 템플릿별 사용자 할 일 수 */
    @Query("select new com.visamate.task.repository.IdCount(t.taskTemplate.id, count(t)) "
            + "from UserTask t where t.taskTemplate.id in :templateIds group by t.taskTemplate.id")
    List<IdCount> countGroupedByTemplate(@Param("templateIds") Collection<Long> templateIds);

    /** 관리자 수동 반영: 한 템플릿의 모든 사용자 할 일 + 비자(기준일) + 사용자 + 서류 (쿼리 1번) */
    @Query("""
            select distinct t from UserTask t
            join fetch t.userVisa v
            join fetch v.user
            left join fetch t.documents d
            left join fetch d.documentTemplate
            where t.taskTemplate.id = :templateId
            """)
    List<UserTask> findAllForRuleApply(@Param("templateId") Long templateId);
}
