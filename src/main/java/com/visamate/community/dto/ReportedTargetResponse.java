package com.visamate.community.dto;

import com.visamate.community.entity.ReportReason;
import com.visamate.community.entity.ReportTargetType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 관리자 신고 목록의 대상 1건 (신고를 대상별로 묶음).
 * postId: 게시글이면 자기 id, 댓글이면 소속 글 id. title: 글 제목 또는 댓글 앞 50자.
 * targetStatus: ACTIVE / HIDDEN / DELETED. aiSummary: 가장 최근 신고에 붙은 AI 요약 (없으면 null).
 */
public record ReportedTargetResponse(
        ReportTargetType targetType,
        Long targetId,
        Long postId,
        String title,
        String content,
        String authorNickname,
        long reportCount,
        Map<ReportReason, Long> reasons,
        List<String> details,
        LocalDateTime latestReportedAt,
        String targetStatus,
        String aiSummary
) {
}
