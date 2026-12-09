package com.visamate.community.repository;

import com.visamate.community.entity.ReportTargetType;

import java.time.LocalDateTime;

/** 관리자 신고 목록: 대상별로 묶은 한 줄 */
public record ReportTargetGroup(ReportTargetType targetType, Long targetId, long reportCount,
                                LocalDateTime latestReportedAt) {
}
