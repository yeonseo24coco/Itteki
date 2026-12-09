package com.visamate.user.dto;

/**
 * 관리자 대시보드용 회원 집계.
 *
 * @param total        탈퇴하지 않은 회원 수
 * @param todaySignups 오늘(Asia/Seoul) 가입한 회원 수 (그 뒤 탈퇴했어도 포함)
 * @param withdrawn    탈퇴 회원 수
 */
public record UserStatsResponse(long total, long todaySignups, long withdrawn) {
}
