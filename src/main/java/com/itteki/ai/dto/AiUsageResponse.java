package com.itteki.ai.dto;

/** GET /api/ai/usage */
public record AiUsageResponse(long used, long limit, long remaining) {
}
