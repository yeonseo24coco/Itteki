package com.visamate.community.dto;

/**
 * 관리자 대시보드용 신고 집계 (ReportAdminService#getStats).
 *
 * @param pendingTargets    처리 대기(PENDING) 신고가 하나라도 있는 대상(글·댓글) 수
 * @param autoHiddenTargets 지금 숨김 상태(글 HIDDEN, 댓글 hidden이고 삭제 안 됨)이면서 PENDING 신고가 남은 대상 수.
 *                          = 신고 누적으로 자동 숨김되어 관리자 확인을 기다리는 대상. 관리자가 HIDE로 처리하면
 *                          신고가 ACCEPTED로 바뀌어 빠지고, RESTORE하면 숨김이 풀려 빠진다
 *                          (숨김 뒤 새 신고가 들어온, 관리자가 숨긴 대상도 드물게 포함될 수 있다)
 */
public record ReportStatsResponse(long pendingTargets, long autoHiddenTargets) {
}
