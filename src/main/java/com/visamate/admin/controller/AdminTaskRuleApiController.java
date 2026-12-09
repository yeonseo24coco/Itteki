package com.visamate.admin.controller;

import com.visamate.admin.service.AdminTaskRuleService;
import com.visamate.document.dto.AdminDocumentRequest;
import com.visamate.document.dto.AdminDocumentResponse;
import com.visamate.global.response.ApiResponse;
import com.visamate.task.dto.RuleApplyRequest;
import com.visamate.task.dto.RuleApplyResponse;
import com.visamate.task.dto.RuleImpactResponse;
import com.visamate.task.dto.TaskTemplateAdminResponse;
import com.visamate.task.dto.TaskTemplateRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 할 일 템플릿·서류 템플릿 관리와 기존 사용자 수동 반영 (ADMIN 전용) */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminTaskRuleApiController {

    private final AdminTaskRuleService service;

    @GetMapping("/visa-types/{id}/task-templates")
    public ApiResponse<List<TaskTemplateAdminResponse>> taskTemplates(@PathVariable Long id) {
        return ApiResponse.ok(service.getTaskTemplates(id));
    }

    @PostMapping("/visa-types/{id}/task-templates")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TaskTemplateAdminResponse> createTaskTemplate(@AuthenticationPrincipal LoginUser admin,
                                                                     @PathVariable Long id,
                                                                     @Valid @RequestBody TaskTemplateRequest request) {
        return ApiResponse.ok(service.createTaskTemplate(admin.getId(), id, request));
    }

    @PutMapping("/task-templates/{id}")
    public ApiResponse<TaskTemplateAdminResponse> updateTaskTemplate(@AuthenticationPrincipal LoginUser admin,
                                                                     @PathVariable Long id,
                                                                     @Valid @RequestBody TaskTemplateRequest request) {
        return ApiResponse.ok(service.updateTaskTemplate(admin.getId(), id, request));
    }

    @PatchMapping("/task-templates/{id}/active")
    public ApiResponse<TaskTemplateAdminResponse> setTaskTemplateActive(@AuthenticationPrincipal LoginUser admin,
                                                                        @PathVariable Long id,
                                                                        @Valid @RequestBody ActiveRequest request) {
        return ApiResponse.ok(service.setTaskTemplateActive(admin.getId(), id, request.active()));
    }

    @PostMapping("/task-templates/{id}/documents")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminDocumentResponse> createDocument(@AuthenticationPrincipal LoginUser admin,
                                                             @PathVariable Long id,
                                                             @Valid @RequestBody AdminDocumentRequest request) {
        return ApiResponse.ok(service.createDocument(admin.getId(), id, request));
    }

    @PutMapping("/documents/{id}")
    public ApiResponse<AdminDocumentResponse> updateDocument(@AuthenticationPrincipal LoginUser admin,
                                                             @PathVariable Long id,
                                                             @Valid @RequestBody AdminDocumentRequest request) {
        return ApiResponse.ok(service.updateDocument(admin.getId(), id, request));
    }

    @PatchMapping("/documents/{id}/active")
    public ApiResponse<AdminDocumentResponse> setDocumentActive(@AuthenticationPrincipal LoginUser admin,
                                                                @PathVariable Long id,
                                                                @Valid @RequestBody ActiveRequest request) {
        return ApiResponse.ok(service.setDocumentActive(admin.getId(), id, request.active()));
    }

    /** 영향 미리보기 (읽기 전용) */
    @GetMapping("/task-templates/{id}/impact")
    public ApiResponse<RuleImpactResponse> impact(@PathVariable Long id) {
        return ApiResponse.ok(service.getImpact(id));
    }

    /** 수동 반영. body { confirm: true } 가 아니면 400 */
    @PostMapping("/task-templates/{id}/apply")
    public ApiResponse<RuleApplyResponse> apply(@AuthenticationPrincipal LoginUser admin, @PathVariable Long id,
                                                @RequestBody RuleApplyRequest request) {
        return ApiResponse.ok(service.apply(admin.getId(), id, request.confirmed()));
    }
}
