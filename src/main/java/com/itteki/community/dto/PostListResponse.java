package com.itteki.community.dto;

import java.util.List;

public record PostListResponse(List<PostSummaryResponse> items, boolean hasNext) {
}
