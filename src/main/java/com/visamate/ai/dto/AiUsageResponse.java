package com.visamate.ai.dto;

/** GET /api/ai/usage */
public record AiUsageResponse(long used, long limit, long remaining) {
}
