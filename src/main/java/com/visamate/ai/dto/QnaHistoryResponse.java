package com.visamate.ai.dto;

import java.time.LocalDateTime;
import java.util.List;

/** GET /api/ai/qna/history */
public record QnaHistoryResponse(List<Item> items, boolean hasNext) {

    public record Item(Long id, String question, String answer, boolean answerable,
                       List<SourceRef> sources, LocalDateTime createdAt) {
    }
}
