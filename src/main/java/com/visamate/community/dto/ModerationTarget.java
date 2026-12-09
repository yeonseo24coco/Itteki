package com.visamate.community.dto;

import com.visamate.community.entity.ReportTargetType;

import java.util.List;

/**
 * ModerationAgent(ai 모듈)에 넘기는 신고 대상 정보. 엔티티를 모듈 밖으로 내보내지 않는다.
 *
 * @param title           게시글이면 제목, 댓글이면 null
 * @param reasons         이 대상에 걸린 모든 신고의 "사유 라벨: 상세" 목록 (오래된 순)
 * @param existingSummary 같은 대상의 다른 신고에 이미 저장된 AI 판별 요약 (없으면 null)
 */
public record ModerationTarget(Long reportId, ReportTargetType targetType, Long targetId,
                               String title, String content, List<String> reasons, String existingSummary) {
}
