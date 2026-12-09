package com.visamate.admin.controller;

import com.visamate.admin.dto.AuditLogResponse;
import com.visamate.admin.entity.AuditTargetType;
import com.visamate.admin.service.AdminAuditService;
import com.visamate.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogApiController {

    private final AdminAuditService auditService;

    /** GET /api/admin/audit-logs?targetType=&page=0&size=30 (최신순) */
    @GetMapping
    public ApiResponse<AuditLogResponse.Page> list(@RequestParam(required = false) AuditTargetType targetType,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "30") int size) {
        return ApiResponse.ok(auditService.getLogs(targetType, page, size));
    }
}
