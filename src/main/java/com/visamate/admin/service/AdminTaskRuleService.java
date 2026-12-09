package com.visamate.admin.service;

import com.visamate.admin.entity.AuditAction;
import com.visamate.admin.entity.AuditTargetType;
import com.visamate.document.dto.AdminDocumentRequest;
import com.visamate.document.dto.AdminDocumentResponse;
import com.visamate.document.service.DocumentTemplateAdminService;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.dto.RuleApplyResponse;
import com.visamate.task.dto.RuleImpactResponse;
import com.visamate.task.dto.TaskTemplateAdminResponse;
import com.visamate.task.dto.TaskTemplateRequest;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.service.TaskRuleApplyService;
import com.visamate.task.service.TaskTemplateAdminService;
import com.visamate.visa.service.VisaRuleAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 할 일 템플릿·서류 템플릿 관리, 기존 사용자 수동 반영 + 변경 이력 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminTaskRuleService {

    private final TaskTemplateAdminService taskTemplateService;
    private final DocumentTemplateAdminService documentService;
    private final TaskRuleApplyService ruleApplyService;
    private final VisaRuleAdminService visaRuleService;
    private final AdminAuditService auditService;

    public List<TaskTemplateAdminResponse> getTaskTemplates(Long visaTypeId) {
        visaRuleService.getVisaTypeEntity(visaTypeId);
        return taskTemplateService.list(visaTypeId);
    }

    @Transactional
    public TaskTemplateAdminResponse createTaskTemplate(Long adminId, Long visaTypeId, TaskTemplateRequest request) {
        TaskTemplateAdminResponse created = taskTemplateService.create(visaRuleService.getVisaTypeEntity(visaTypeId),
                visaRuleService.getStageEntity(request.stageId()), request);
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.TASK_TEMPLATE, created.id(),
                "생성: " + created.title() + " (" + created.stageName() + ")");
        return created;
    }

    @Transactional
    public TaskTemplateAdminResponse updateTaskTemplate(Long adminId, Long id, TaskTemplateRequest request) {
        TaskTemplateAdminResponse before = taskTemplateService.get(id);
        TaskTemplateAdminResponse after = taskTemplateService.update(id,
                visaRuleService.getStageEntity(request.stageId()), request);
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.TASK_TEMPLATE, id,
                ChangeSummary.diff(before, after));
        return after;
    }

    @Transactional
    public TaskTemplateAdminResponse setTaskTemplateActive(Long adminId, Long id, boolean active) {
        TaskTemplateAdminResponse before = taskTemplateService.get(id);
        TaskTemplateAdminResponse after = taskTemplateService.setActive(id, active);
        auditService.record(adminId, active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                AuditTargetType.TASK_TEMPLATE, id,
                "active: " + before.active() + " → " + after.active() + " (" + after.title() + ")");
        return after;
    }

    // ---- 서류 템플릿 ----

    @Transactional
    public AdminDocumentResponse createDocument(Long adminId, Long taskTemplateId, AdminDocumentRequest request) {
        TaskTemplate taskTemplate = taskTemplateService.getEntity(taskTemplateId);
        AdminDocumentResponse created = documentService.create(taskTemplate, request);
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.DOCUMENT_TEMPLATE, created.id(),
                "생성: " + created.name() + " (할 일: " + taskTemplate.getTitle() + ")");
        return created;
    }

    @Transactional
    public AdminDocumentResponse updateDocument(Long adminId, Long id, AdminDocumentRequest request) {
        AdminDocumentResponse before = documentService.get(id);
        AdminDocumentResponse after = documentService.update(id, request);
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.DOCUMENT_TEMPLATE, id,
                ChangeSummary.diff(before, after));
        return after;
    }

    @Transactional
    public AdminDocumentResponse setDocumentActive(Long adminId, Long id, boolean active) {
        AdminDocumentResponse before = documentService.get(id);
        AdminDocumentResponse after = documentService.setActive(id, active);
        auditService.record(adminId, active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                AuditTargetType.DOCUMENT_TEMPLATE, id,
                "active: " + before.active() + " → " + after.active() + " (" + after.name() + ")");
        return after;
    }

    // ---- 수동 반영 ----

    /** 읽기 전용 미리보기 */
    public RuleImpactResponse getImpact(Long taskTemplateId) {
        return ruleApplyService.preview(taskTemplateId);
    }

    /** confirm=true일 때만 한 트랜잭션으로 반영하고 이력을 남긴다 */
    @Transactional
    public RuleApplyResponse apply(Long adminId, Long taskTemplateId, boolean confirmed) {
        if (!confirmed) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "영향을 확인한 뒤 confirm을 true로 보내 주세요.");
        }
        TaskTemplate template = taskTemplateService.getEntity(taskTemplateId);
        RuleApplyResponse result = ruleApplyService.apply(taskTemplateId);
        auditService.record(adminId, AuditAction.APPLY, AuditTargetType.TASK_TEMPLATE, taskTemplateId,
                "수동 반영(" + template.getTitle() + "): 할 일 " + result.updatedTasks() + "건 갱신, 서류 +"
                        + result.addedDocuments() + "/-" + result.removedDocuments() + ", 완료·건너뜀 "
                        + result.skippedClosed() + "건 제외");
        return result;
    }
}
