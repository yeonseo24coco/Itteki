package com.visamate.community.dto;

import java.util.List;

public record ReportedTargetListResponse(List<ReportedTargetResponse> items, boolean hasNext) {
}
