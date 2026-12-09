package com.visamate.ai.dto;

import com.visamate.ai.entity.WritingType;

import java.time.LocalDateTime;

/** 내 초안 목록 항목. title은 본문 앞 30자 */
public record WritingDraftSummaryResponse(Long id, WritingType writingType, String writingTypeLabel, String title,
                                          int revision, boolean reviewed, LocalDateTime updatedAt) {
}
