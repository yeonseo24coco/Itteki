package com.visamate.task.repository;

import com.visamate.task.entity.TaskTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TaskTemplateRepository extends JpaRepository<TaskTemplate, Long> {

    /** 할 일 자동 생성용: 단계까지 한 번에 로딩 */
    @Query("""
            select t from TaskTemplate t
            join fetch t.stage s
            where t.visaType.id = :visaTypeId and t.active = true
            order by s.sortOrder, t.sortOrder
            """)
    List<TaskTemplate> findActiveByVisaTypeId(@Param("visaTypeId") Long visaTypeId);

    /** 관리자: 비활성 포함, 단계 함께 로딩 (단계·템플릿 순) */
    @Query("""
            select t from TaskTemplate t join fetch t.stage s
            where t.visaType.id = :visaTypeId
            order by s.sortOrder, t.sortOrder, t.id
            """)
    List<TaskTemplate> findAllForAdmin(@Param("visaTypeId") Long visaTypeId);

    @Query("""
            select t from TaskTemplate t join fetch t.stage join fetch t.visaType
            where t.id = :id
            """)
    java.util.Optional<TaskTemplate> findWithStageById(@Param("id") Long id);

    long countByStageId(Long stageId);

    /** 관리자: 비자 종류별 할 일 템플릿 수 */
    @Query("select new com.visamate.task.repository.IdCount(t.visaType.id, count(t)) "
            + "from TaskTemplate t group by t.visaType.id")
    List<IdCount> countGroupedByVisaType();

    /** 비자 종류별로 활성 할 일 템플릿이 쓰는 기준일 종류 (중복 없음, 집계 쿼리 한 번) */
    @Query("""
            select distinct new com.visamate.task.repository.VisaTypeBaseDate(t.visaType.id, t.baseDateType)
            from TaskTemplate t
            where t.active = true and t.baseDateType is not null and t.offsetDays is not null
              and t.visaType.id in :visaTypeIds
            """)
    List<VisaTypeBaseDate> findUsedBaseDateTypes(@Param("visaTypeIds") java.util.Collection<Long> visaTypeIds);

    /** 관리자: 단계별 할 일 템플릿 수 */
    @Query("select new com.visamate.task.repository.IdCount(t.stage.id, count(t)) "
            + "from TaskTemplate t where t.visaType.id = :visaTypeId group by t.stage.id")
    List<IdCount> countGroupedByStage(@Param("visaTypeId") Long visaTypeId);
}
