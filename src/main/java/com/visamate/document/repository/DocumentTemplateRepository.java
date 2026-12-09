package com.visamate.document.repository;

import com.visamate.document.entity.DocumentTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface DocumentTemplateRepository extends JpaRepository<DocumentTemplate, Long> {

    /** 할 일 생성 시 템플릿별로 따로 조회하지 않고 IN 쿼리 한 번으로 가져온다 */
    @Query("""
            select d from DocumentTemplate d
            where d.taskTemplate.id in :taskTemplateIds and d.active = true
            order by d.sortOrder
            """)
    List<DocumentTemplate> findByTaskTemplateIds(@Param("taskTemplateIds") Collection<Long> taskTemplateIds);

    /** 알림 생성기: 쓰이는 유효 일수 종류 (만료일 → 발급일 후보 계산용) */
    @Query("select distinct d.validityDays from DocumentTemplate d where d.validityDays is not null")
    List<Integer> findDistinctValidityDays();

    /** 관리자: 비활성 포함 */
    List<DocumentTemplate> findByTaskTemplateIdInOrderBySortOrderAscIdAsc(Collection<Long> taskTemplateIds);
}
