package com.visamate.ai.dto;

import java.util.List;

public record QnaResponse(Long historyId, String answer, boolean answerable, List<SourceRef> sources, long remaining) {
}
