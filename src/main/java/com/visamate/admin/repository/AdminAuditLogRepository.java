package com.visamate.admin.repository;

import com.visamate.admin.entity.AdminAuditLog;
import com.visamate.admin.entity.AuditTargetType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, Long> {

    /** 최신순, 관리자 fetch join (N+1 없음), Slice라 COUNT 없음. targetType이 null이면 전체 */
    @Query("""
            select l from AdminAuditLog l join fetch l.admin
            where (:targetType is null or l.targetType = :targetType)
            order by l.createdAt desc, l.id desc
            """)
    Slice<AdminAuditLog> findRecent(@Param("targetType") AuditTargetType targetType, Pageable pageable);
}
