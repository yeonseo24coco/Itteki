package com.visamate.tip.repository;

import com.visamate.tip.entity.Tip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TipRepository extends JpaRepository<Tip, Long> {

    /** 여러 할 일 템플릿의 활성 꿀팁을 한 번에 (IN 쿼리 1번). 템플릿 id → sortOrder 순 */
    @Query("""
            select t from Tip t
            where t.taskTemplate.id in :taskTemplateIds and t.active = true
            order by t.taskTemplate.id, t.sortOrder, t.id
            """)
    List<Tip> findActiveByTaskTemplateIds(@Param("taskTemplateIds") Collection<Long> taskTemplateIds);
}
