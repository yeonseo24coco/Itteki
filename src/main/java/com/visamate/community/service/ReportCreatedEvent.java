package com.visamate.community.service;

/**
 * 신고가 저장된 뒤 발행된다 (같은 트랜잭션 안에서). 지금은 리스너가 없고,
 * 이후 ModerationAgent가 구독해 Report.attachAiSummary로 판별 요약을 남긴다.
 */
public record ReportCreatedEvent(Long reportId) {
}
