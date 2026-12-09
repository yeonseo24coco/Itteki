package com.visamate.task.dto;

import java.util.List;

/**
 * 타임라인: 단계(Stage)별로 묶은 할 일 목록 + 진행률.
 */
public record TimelineResponse(
        Long userVisaId,
        int totalCount,
        int closedCount,
        List<StageGroup> stages
) {

    public record StageGroup(Long stageId, String name, List<UserTaskResponse> tasks) {
    }
}
