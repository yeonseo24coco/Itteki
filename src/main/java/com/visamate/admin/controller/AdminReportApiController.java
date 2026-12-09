package com.visamate.admin.controller;

import com.visamate.community.dto.ReportResolveRequest;
import com.visamate.community.dto.ReportedTargetListResponse;
import com.visamate.community.entity.ReportStatus;
import com.visamate.community.service.ReportAdminService;
import com.visamate.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 신고 처리 (관리자 전용: SecurityConfig가 /api/admin/** 에 ROLE_ADMIN 요구) */
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class AdminReportApiController {

    private final ReportAdminService reportAdminService;

    /** GET /api/admin/reports?status=PENDING&page=0&size=20 — 대상별로 묶은 신고, 최근 신고 순 */
    @GetMapping
    public ApiResponse<ReportedTargetListResponse> list(@RequestParam(defaultValue = "PENDING") ReportStatus status,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(reportAdminService.getReportedTargets(status, page, size));
    }

    @PostMapping("/resolve")
    public ApiResponse<Void> resolve(@Valid @RequestBody ReportResolveRequest request) {
        reportAdminService.resolve(request);
        return ApiResponse.ok();
    }
}
