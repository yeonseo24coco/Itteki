package com.visamate.ai.dto;

import com.visamate.ai.entity.AgentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 대시보드용 하루 AI 사용 통계 (AiStatsService#getDailyStats).
 *
 * @param calls            그날(Asia/Seoul) 호출 로그 수 (사용자 + 시스템, 성공·실패·진행 중 모두)
 * @param systemCalls      user가 없는 시스템 호출 수 (ModerationAgent)
 * @param estimatedCostUsd 설정 단가(visamate.ai.pricing)로 계산한 예상 비용. 가짜(fake) 호출은 제외
 */
public record AiDailyStats(
        LocalDate date,
        long calls,
        long successCalls,
        long systemCalls,
        long inputTokens,
        long outputTokens,
        long cacheReadTokens,
        long cacheCreationTokens,
        BigDecimal estimatedCostUsd,
        List<AgentCount> byAgent
) {

    public record AgentCount(AgentType agentType, long calls) {
    }
}
