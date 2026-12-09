package com.visamate.task.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.task.dto.TaskStatusUpdateRequest;
import com.visamate.task.dto.TimelineResponse;
import com.visamate.task.dto.UserTaskResponse;
import com.visamate.task.service.UserTaskService;
import com.visamate.user.service.LoginUser;
import com.visamate.visa.service.UserVisaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskApiController {

    private final UserTaskService userTaskService;
    private final UserVisaService userVisaService;

    /** 타임라인: GET /api/tasks?userVisaId=1 */
    @GetMapping
    public ApiResponse<TimelineResponse> timeline(@AuthenticationPrincipal LoginUser loginUser,
                                                  @RequestParam Long userVisaId) {
        userVisaService.verifyOwner(loginUser.getId(), userVisaId);
        return ApiResponse.ok(userTaskService.getTimeline(userVisaId));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<UserTaskResponse> changeStatus(@AuthenticationPrincipal LoginUser loginUser,
                                                      @PathVariable Long id,
                                                      @Valid @RequestBody TaskStatusUpdateRequest request) {
        return ApiResponse.ok(userTaskService.changeStatus(loginUser.getId(), id, request.status()));
    }
}
