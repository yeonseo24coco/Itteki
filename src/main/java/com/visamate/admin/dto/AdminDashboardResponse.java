package com.visamate.admin.dto;

import com.visamate.ai.dto.AiDailyStats;
import com.visamate.ai.entity.AgentType;
import com.visamate.community.dto.ReportStatsResponse;
import com.visamate.user.dto.UserStatsResponse;
import com.visamate.visa.dto.VisaStatsResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** GET /api/admin/dashboard */
public record AdminDashboardResponse(
        Users users,
        Visas visas,
        Reports reports,
        Ai ai,
        LocalDateTime generatedAt
) {

    public record Users(long total, long todaySignups, long withdrawn) {
        public static Users from(UserStatsResponse stats) {
            return new Users(stats.total(), stats.todaySignups(), stats.withdrawn());
        }
    }

    public record Visas(long total, List<TypeCount> byType) {
        public static Visas from(VisaStatsResponse stats) {
            return new Visas(stats.total(),
                    stats.byType().stream().map(t -> new TypeCount(t.name(), t.count())).toList());
        }
    }

    public record TypeCount(String name, long count) {
    }

    public record Reports(long pendingTargets, long autoHiddenTargets) {
        public static Reports from(ReportStatsResponse stats) {
            return new Reports(stats.pendingTargets(), stats.autoHiddenTargets());
        }
    }

    /** estimatedCostUsd는 JSON number (BigDecimal) */
    public record Ai(LocalDate date, long calls, long successCalls, long systemCalls,
                     long inputTokens, long outputTokens, long cacheReadTokens, long cacheCreationTokens,
                     BigDecimal estimatedCostUsd, List<AgentCount> byAgent) {
        public static Ai from(AiDailyStats stats) {
            return new Ai(stats.date(), stats.calls(), stats.successCalls(), stats.systemCalls(),
                    stats.inputTokens(), stats.outputTokens(), stats.cacheReadTokens(), stats.cacheCreationTokens(),
                    stats.estimatedCostUsd(),
                    stats.byAgent().stream().map(a -> new AgentCount(a.agentType(), a.calls())).toList());
        }
    }

    public record AgentCount(AgentType agentType, long calls) {
    }
}
