package com.visamate.task.dto;

import com.visamate.task.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record TaskStatusUpdateRequest(

        @NotNull(message = "상태를 선택해 주세요.")
        TaskStatus status
) {
}
