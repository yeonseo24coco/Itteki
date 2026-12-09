package com.visamate.community.repository;

import com.visamate.community.entity.Report;
import com.visamate.community.entity.ReportStatus;
import com.visamate.community.entity.ReportTargetType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType targetType, Long targetId);

    /** 자동 숨김 판단: 대상에 걸린 대기 신고의 서로 다른 신고자 수 */
    @Query("""
            select count(distinct r.reporter.id) from Report r
            where r.targetType = :targetType and r.targetId = :targetId and r.status = :status
            """)
    long countDistinctReporters(@Param("targetType") ReportTargetType targetType, @Param("targetId") Long targetId,
                                @Param("status") ReportStatus status);

    /** 관리자 목록: 대상별 묶음, 최근 신고 순 (Slice라 COUNT 쿼리 없음) */
    @Query("""
            select new com.visamate.community.repository.ReportTargetGroup(
                r.targetType, r.targetId, count(r), max(r.createdAt))
            from Report r
            where r.status = :status
            group by r.targetType, r.targetId
            order by max(r.createdAt) desc, r.targetType asc, r.targetId desc
            """)
    Slice<ReportTargetGroup> findTargetGroups(@Param("status") ReportStatus status, Pageable pageable);

    /** 한 페이지 대상들의 신고 전부 (사유별 집계·상세·AI 요약용) */
    @Query("""
            select r from Report r
            where r.status = :status and r.targetType = :targetType and r.targetId in :targetIds
            order by r.createdAt desc, r.id desc
            """)
    List<Report> findByTargets(@Param("status") ReportStatus status, @Param("targetType") ReportTargetType targetType,
                               @Param("targetIds") Collection<Long> targetIds);

    /** 대시보드: 대기 신고가 있는 대상 수 (종류별) */
    @Query("""
            select count(distinct r.targetId) from Report r
            where r.targetType = :targetType and r.status = com.visamate.community.entity.ReportStatus.PENDING
            """)
    long countPendingTargets(@Param("targetType") ReportTargetType targetType);

    /** 대시보드: 숨김(HIDDEN) 글 중 대기 신고가 남은 것 */
    @Query("""
            select count(distinct p.id) from Report r, Post p
            where r.targetType = com.visamate.community.entity.ReportTargetType.POST and r.targetId = p.id
              and r.status = com.visamate.community.entity.ReportStatus.PENDING
              and p.status = com.visamate.community.entity.PostStatus.HIDDEN
            """)
    long countHiddenPostsWithPendingReports();

    /** 대시보드: 숨김 댓글(삭제 제외) 중 대기 신고가 남은 것 */
    @Query("""
            select count(distinct c.id) from Report r, Comment c
            where r.targetType = com.visamate.community.entity.ReportTargetType.COMMENT and r.targetId = c.id
              and r.status = com.visamate.community.entity.ReportStatus.PENDING
              and c.hidden = true and c.deleted = false
            """)
    long countHiddenCommentsWithPendingReports();

    /** 관리자 처리: 대상의 대기 신고를 한 번에 ACCEPTED/REJECTED로 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Report r set r.status = :newStatus, r.processedAt = :now
            where r.targetType = :targetType and r.targetId = :targetId and r.status = :pending
            """)
    int processPending(@Param("targetType") ReportTargetType targetType, @Param("targetId") Long targetId,
                       @Param("pending") ReportStatus pending, @Param("newStatus") ReportStatus newStatus,
                       @Param("now") LocalDateTime now);

    /** ModerationAgent: 같은 대상의 신고 전부 (사유 목록·기존 AI 요약 재사용) */
    List<Report> findByTargetTypeAndTargetIdOrderByIdAsc(ReportTargetType targetType, Long targetId);
}
