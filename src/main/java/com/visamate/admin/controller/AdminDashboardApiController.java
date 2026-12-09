package com.visamate.admin.controller;

import com.visamate.admin.dto.AdminDashboardResponse;
import com.visamate.admin.service.AdminDashboardService;
import com.visamate.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 대시보드 (SecurityConfig가 /api/admin/** 에 ROLE_ADMIN 요구) */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardApiController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping
    public ApiResponse<AdminDashboardResponse> dashboard() {
        return ApiResponse.ok(adminDashboardService.getDashboard());
    }
}
