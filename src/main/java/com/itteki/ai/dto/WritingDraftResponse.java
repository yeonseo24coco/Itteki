package com.itteki.ai.dto;

import com.itteki.ai.entity.WritingType;

import java.time.LocalDateTime;

/** feedback은 첨삭 전·수정 후면 null */
public record WritingDraftResponse(Long id, WritingType writingType, String writingTypeLabel, String content,
                                   int revision, WritingFeedback feedback, LocalDateTime updatedAt) {
}
