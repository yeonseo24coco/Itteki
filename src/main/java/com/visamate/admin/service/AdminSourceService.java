package com.visamate.admin.service;

import com.visamate.admin.entity.AuditAction;
import com.visamate.admin.entity.AuditTargetType;
import com.visamate.source.dto.AdminSourceRequest;
import com.visamate.source.dto.AdminSourceResponse;
import com.visamate.source.service.OfficialSourceAdminService;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.service.VisaRuleAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 공식 문서 관리 + 변경 이력 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminSourceService {

    private final OfficialSourceAdminService sourceService;
    private final VisaRuleAdminService visaRuleService;
    private final AdminAuditService auditService;

    public List<AdminSourceResponse> list(Boolean active, String q) {
        return sourceService.list(active, q);
    }

    public AdminSourceResponse get(Long id) {
        return sourceService.get(id);
    }

    @Transactional
    public AdminSourceResponse create(Long adminId, AdminSourceRequest request) {
        AdminSourceResponse created = sourceService.create(visaType(request), request);
        auditService.record(adminId, AuditAction.CREATE, AuditTargetType.SOURCE, created.id(),
                "생성: " + created.title());
        return created;
    }

    @Transactional
    public AdminSourceResponse update(Long adminId, Long id, AdminSourceRequest request) {
        AdminSourceResponse before = sourceService.get(id);
        VisaType visaType = visaType(request);
        AdminSourceResponse after = sourceService.update(id, visaType, request);
        auditService.record(adminId, AuditAction.UPDATE, AuditTargetType.SOURCE, id,
                ChangeSummary.diff(before, after));
        return after;
    }

    @Transactional
    public AdminSourceResponse setActive(Long adminId, Long id, boolean active) {
        AdminSourceResponse before = sourceService.get(id);
        AdminSourceResponse after = sourceService.setActive(id, active);
        auditService.record(adminId, active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE, AuditTargetType.SOURCE,
                id, "active: " + before.active() + " → " + after.active() + " (" + after.title() + ")");
        return after;
    }

    private VisaType visaType(AdminSourceRequest request) {
        return request.visaTypeId() == null ? null : visaRuleService.getVisaTypeEntity(request.visaTypeId());
    }
}
