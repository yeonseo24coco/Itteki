package com.visamate.admin.controller;

import com.visamate.admin.service.AdminSourceService;
import com.visamate.global.response.ApiResponse;
import com.visamate.source.dto.AdminSourceRequest;
import com.visamate.source.dto.AdminSourceResponse;
import com.visamate.user.service.LoginUser;
import com.visamate.visa.dto.ActiveRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 공식 문서 관리 (SecurityConfig가 /api/admin/** 에 ROLE_ADMIN 요구) */
@RestController
@RequestMapping("/api/admin/sources")
@RequiredArgsConstructor
public class AdminSourceApiController {

    private final AdminSourceService sourceService;

    @GetMapping
    public ApiResponse<List<AdminSourceResponse>> list(@RequestParam(required = false) Boolean active,
                                                       @RequestParam(required = false) String q) {
        return ApiResponse.ok(sourceService.list(active, q));
    }

    @GetMapping("/{id}")
    public ApiResponse<AdminSourceResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(sourceService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminSourceResponse> create(@AuthenticationPrincipal LoginUser admin,
                                                   @Valid @RequestBody AdminSourceRequest request) {
        return ApiResponse.ok(sourceService.create(admin.getId(), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AdminSourceResponse> update(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id,
                                                   @Valid @RequestBody AdminSourceRequest request) {
        return ApiResponse.ok(sourceService.update(admin.getId(), id, request));
    }

    @PatchMapping("/{id}/active")
    public ApiResponse<AdminSourceResponse> setActive(@AuthenticationPrincipal LoginUser admin,
                                                      @PathVariable Long id,
                                                      @Valid @RequestBody ActiveRequest request) {
        return ApiResponse.ok(sourceService.setActive(admin.getId(), id, request.active()));
    }
}
