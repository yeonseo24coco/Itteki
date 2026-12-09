package com.visamate.admin.service;

import com.visamate.admin.dto.AdminStageResponse;
import com.visamate.admin.dto.AdminVisaTypeResponse;
import com.visamate.admin.entity.AuditAction;
import com.visamate.admin.entity.AuditTargetType;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.service.TaskTemplateAdminService;
import com.visamate.visa.dto.AdminCountryResponse;
import com.visamate.visa.dto.OfficeRequest;
import com.visamate.visa.dto.OfficeResponse;
import com.visamate.visa.dto.PeriodRequest;
import com.visamate.visa.dto.PeriodResponse;
import com.visamate.visa.dto.StageAdminView;
import com.visamate.visa.dto.StageRequest;
import com.visamate.visa.dto.VisaTypeAdminView;
import com.visamate.visa.dto.VisaTypeCreateRequest;
import com.visamate.visa.dto.VisaTypeUpdateRequest;
import com.visamate.visa.service.VisaRuleAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** 비자 종류·단계·접수 기간·공관 관리 + 변경 이력. task 모듈 소관 값(템플릿 수)을 합친다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminVisaRuleService {

    private final VisaRuleAdminService visaRuleService;
    private final TaskTemplateAdminService taskTemplateService;
    private final AdminAuditService auditService;

    public List<AdminCountryResponse> getCountries() {
        return visaRuleService.getCountries();
    }

    // ---- 비자 종류 ----

    public List<AdminVisaTypeResponse> getVisaTypes() {
        Map<Long, Long> counts = taskTemplateService.countByVisaType();
        return visaRuleService.getVisaTypes().stream()
                .map(view -> AdminVisaTypeResponse.of(view, counts.getOrDefault(view.id(), 0L))).toList();
    }

    @Transactional
    public AdminVisaTypeResponse createVisaType(Long adminId, VisaTypeCreateRequest request) {
        AdminVisaTypeResponse created = withCount(visaRuleService.createVisaType(request));
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.VISA_TYPE, created.id(),
                "생성: " + created.code() + " " + created.name());
        return created;
    }

    @Transactional
    public AdminVisaTypeResponse updateVisaType(Long adminId, Long id, VisaTypeUpdateRequest request) {
        AdminVisaTypeResponse before = withCount(visaRuleService.getVisaType(id));
        AdminVisaTypeResponse after = withCount(visaRuleService.updateVisaType(id, request));
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.VISA_TYPE, id,
                ChangeSummary.diff(before, after));
        return after;
    }

    @Transactional
    public AdminVisaTypeResponse setVisaTypeActive(Long adminId, Long id, boolean active) {
        AdminVisaTypeResponse before = withCount(visaRuleService.getVisaType(id));
        AdminVisaTypeResponse after = withCount(visaRuleService.setVisaTypeActive(id, active));
        auditService.record(adminId, active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                AuditTargetType.VISA_TYPE, id,
                "active: " + before.active() + " → " + after.active() + " (" + after.code() + ")");
        return after;
    }

    private AdminVisaTypeResponse withCount(VisaTypeAdminView view) {
        return AdminVisaTypeResponse.of(view, taskTemplateService.countByVisaType().getOrDefault(view.id(), 0L));
    }

    // ---- 단계 ----

    public List<AdminStageResponse> getStages(Long visaTypeId) {
        List<StageAdminView> stages = visaRuleService.getStages(visaTypeId);
        Map<Long, Long> counts = taskTemplateService.countByStage(visaTypeId);
        return stages.stream().map(view -> AdminStageResponse.of(view, counts.getOrDefault(view.id(), 0L))).toList();
    }

    @Transactional
    public AdminStageResponse createStage(Long adminId, Long visaTypeId, StageRequest request) {
        AdminStageResponse created = AdminStageResponse.of(visaRuleService.createStage(visaTypeId, request), 0);
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.STAGE, created.id(),
                "생성: " + created.name());
        return created;
    }

    @Transactional
    public AdminStageResponse updateStage(Long adminId, Long id, StageRequest request) {
        AdminStageResponse before = stage(visaRuleService.getStage(id));
        AdminStageResponse after = stage(visaRuleService.updateStage(id, request));
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.STAGE, id,
                ChangeSummary.diff(before, after));
        return after;
    }

    /** 할 일 템플릿이 하나라도 있으면 409 */
    @Transactional
    public void deleteStage(Long adminId, Long id) {
        StageAdminView view = visaRuleService.getStage(id);
        if (taskTemplateService.countInStage(id) > 0) {
            throw new BusinessException(ErrorCode.STAGE_IN_USE);
        }
        visaRuleService.deleteStage(id);
        auditService.record(adminId, AuditAction.DELETE, AuditTargetType.STAGE, id, "삭제: " + view.name());
    }

    private AdminStageResponse stage(StageAdminView view) {
        return AdminStageResponse.of(view, taskTemplateService.countInStage(view.id()));
    }

    // ---- 접수 기간 ----

    public List<PeriodResponse> getPeriods(Long visaTypeId) {
        return visaRuleService.getPeriods(visaTypeId);
    }

    @Transactional
    public PeriodResponse createPeriod(Long adminId, Long visaTypeId, PeriodRequest request) {
        PeriodResponse created = visaRuleService.createPeriod(visaTypeId, request);
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.PERIOD, created.id(),
                "생성: " + created.applicationYear() + "년 " + created.roundNo() + "차 "
                        + created.startDate() + " ~ " + created.endDate());
        return created;
    }

    @Transactional
    public PeriodResponse updatePeriod(Long adminId, Long id, PeriodRequest request) {
        PeriodResponse before = visaRuleService.getPeriod(id);
        PeriodResponse after = visaRuleService.updatePeriod(id, request);
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.PERIOD, id,
                ChangeSummary.diff(before, after));
        return after;
    }

    @Transactional
    public void deletePeriod(Long adminId, Long id) {
        PeriodResponse before = visaRuleService.getPeriod(id);
        visaRuleService.deletePeriod(id);
        auditService.record(adminId, AuditAction.DELETE, AuditTargetType.PERIOD, id,
                "삭제: " + before.applicationYear() + "년 " + before.roundNo() + "차 "
                        + before.startDate() + " ~ " + before.endDate());
    }

    // ---- 공관 ----

    public List<OfficeResponse> getOffices() {
        return visaRuleService.getOffices();
    }

    @Transactional
    public OfficeResponse createOffice(Long adminId, OfficeRequest request) {
        OfficeResponse created = visaRuleService.createOffice(request);
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.OFFICE, created.id(),
                "생성: " + created.name());
        return created;
    }

    @Transactional
    public OfficeResponse updateOffice(Long adminId, Long id, OfficeRequest request) {
        OfficeResponse before = visaRuleService.getOffice(id);
        OfficeResponse after = visaRuleService.updateOffice(id, request);
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.OFFICE, id,
                ChangeSummary.diff(before, after));
        return after;
    }
}
