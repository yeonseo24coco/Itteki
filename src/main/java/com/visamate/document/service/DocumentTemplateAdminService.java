package com.visamate.document.service;

import com.visamate.document.dto.AdminDocumentRequest;
import com.visamate.document.dto.AdminDocumentResponse;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.entity.TaskTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 서류 템플릿 관리 (관리자). 할 일 템플릿은 호출 측이 조회해서 넘긴다 (document ↔ task 서비스 순환 방지).
 * 비활성 템플릿은 ChecklistService가 걸러 신규 생성·프로필 동기화에서 제외된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentTemplateAdminService {

    private final DocumentTemplateRepository documentTemplateRepository;

    /** 할 일 템플릿별 서류 템플릿 (비활성 포함, 정렬 순) — 쿼리 1번 */
    public Map<Long, List<AdminDocumentResponse>> getByTaskTemplateIds(Collection<Long> taskTemplateIds) {
        if (taskTemplateIds.isEmpty()) {
            return Map.of();
        }
        return documentTemplateRepository.findByTaskTemplateIdInOrderBySortOrderAscIdAsc(taskTemplateIds).stream()
                .collect(Collectors.groupingBy(template -> template.getTaskTemplate().getId(),
                        Collectors.mapping(AdminDocumentResponse::from, Collectors.toList())));
    }

    public AdminDocumentResponse get(Long id) {
        return AdminDocumentResponse.from(find(id));
    }

    /** 이 서류 템플릿이 속한 할 일 템플릿 id (감사 로그·반영 안내용) */
    public Long getTaskTemplateId(Long id) {
        return find(id).getTaskTemplate().getId();
    }

    @Transactional
    public AdminDocumentResponse create(TaskTemplate taskTemplate, AdminDocumentRequest request) {
        DocumentTemplate template = DocumentTemplate.create(taskTemplate, request.name(), request.description(),
                request.issuer(), request.validityDays(), request.applicantCondition(), request.required(),
                request.sortOrder());
        template.changeFormVersion(request.formVersion());
        return AdminDocumentResponse.from(documentTemplateRepository.save(template));
    }

    @Transactional
    public AdminDocumentResponse update(Long id, AdminDocumentRequest request) {
        DocumentTemplate template = find(id);
        template.update(request.name(), request.description(), request.issuer(), request.validityDays(),
                request.formVersion(), request.applicantCondition(), request.required(), request.sortOrder());
        documentTemplateRepository.flush();
        return AdminDocumentResponse.from(template);
    }

    @Transactional
    public AdminDocumentResponse setActive(Long id, boolean active) {
        DocumentTemplate template = find(id);
        if (active) {
            template.activate();
        } else {
            template.deactivate();
        }
        documentTemplateRepository.flush();
        return AdminDocumentResponse.from(template);
    }

    private DocumentTemplate find(Long id) {
        return documentTemplateRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.DOCUMENT_TEMPLATE_NOT_FOUND));
    }
}
