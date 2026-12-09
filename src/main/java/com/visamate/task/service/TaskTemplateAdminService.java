package com.visamate.task.service;

import com.visamate.document.dto.AdminDocumentResponse;
import com.visamate.document.service.DocumentTemplateAdminService;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.dto.TaskTemplateAdminResponse;
import com.visamate.task.dto.TaskTemplateRequest;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.IdCount;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.task.repository.UserTaskRepository;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 할 일 템플릿 관리 (관리자). 비자 종류·단계는 호출 측(admin)이 visa 모듈에서 조회해서 넘긴다 (task → visa 순환 방지).
 * 신규 등록자는 항상 현재(활성) 템플릿으로 할 일을 만든다 (UserTaskService.generate). 기존 사용자에게는 수동 반영만.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskTemplateAdminService {

    private final TaskTemplateRepository taskTemplateRepository;
    private final UserTaskRepository userTaskRepository;
    private final DocumentTemplateAdminService documentTemplateAdminService;

    /** 비자 종류의 할 일 템플릿 전체 (비활성 포함) + 사용자 할 일 수 + 서류 템플릿 — 쿼리 3번 */
    public List<TaskTemplateAdminResponse> list(Long visaTypeId) {
        List<TaskTemplate> templates = taskTemplateRepository.findAllForAdmin(visaTypeId);
        return toResponses(templates);
    }

    public TaskTemplateAdminResponse get(Long id) {
        return toResponses(List.of(getEntity(id))).get(0);
    }

    /** 다른 모듈(document, admin)이 연관관계를 걸 때 쓰는 엔티티 조회 (단계·비자 종류 로딩) */
    public TaskTemplate getEntity(Long id) {
        return taskTemplateRepository.findWithStageById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.TASK_TEMPLATE_NOT_FOUND));
    }

    @Transactional
    public TaskTemplateAdminResponse create(VisaType visaType, Stage stage, TaskTemplateRequest request) {
        verifyStageBelongsTo(visaType.getId(), stage);
        TaskTemplate template = taskTemplateRepository.save(TaskTemplate.create(visaType, stage, request.title(),
                request.description(), request.baseDateType(), request.offsetDays(), request.sortOrder(),
                request.dueRuleOfficialOrDefault(), request.sourceUrl()));
        return TaskTemplateAdminResponse.of(template, 0, List.of());
    }

    @Transactional
    public TaskTemplateAdminResponse update(Long id, Stage stage, TaskTemplateRequest request) {
        TaskTemplate template = getEntity(id);
        verifyStageBelongsTo(template.getVisaType().getId(), stage);
        template.update(stage, request.title(), request.description(), request.baseDateType(),
                request.offsetDays(), request.sortOrder(), request.dueRuleOfficialOrDefault(), request.sourceUrl());
        taskTemplateRepository.flush();
        return get(id);
    }

    @Transactional
    public TaskTemplateAdminResponse setActive(Long id, boolean active) {
        TaskTemplate template = getEntity(id);
        if (active) {
            template.activate();
        } else {
            template.deactivate();
        }
        taskTemplateRepository.flush();
        return get(id);
    }

    /** 비자 종류별 할 일 템플릿 수 (admin이 비자 종류 목록에 합친다) */
    public Map<Long, Long> countByVisaType() {
        return toMap(taskTemplateRepository.countGroupedByVisaType());
    }

    /** 한 비자 종류의 단계별 할 일 템플릿 수 */
    public Map<Long, Long> countByStage(Long visaTypeId) {
        return toMap(taskTemplateRepository.countGroupedByStage(visaTypeId));
    }

    public long countInStage(Long stageId) {
        return taskTemplateRepository.countByStageId(stageId);
    }

    private List<TaskTemplateAdminResponse> toResponses(List<TaskTemplate> templates) {
        if (templates.isEmpty()) {
            return List.of();
        }
        List<Long> ids = templates.stream().map(TaskTemplate::getId).toList();
        Map<Long, Long> userTaskCounts = toMap(userTaskRepository.countGroupedByTemplate(ids));
        Map<Long, List<AdminDocumentResponse>> documents = documentTemplateAdminService.getByTaskTemplateIds(ids);
        return templates.stream()
                .map(template -> TaskTemplateAdminResponse.of(template,
                        userTaskCounts.getOrDefault(template.getId(), 0L),
                        documents.getOrDefault(template.getId(), List.of())))
                .toList();
    }

    private static Map<Long, Long> toMap(List<IdCount> counts) {
        return counts.stream().collect(Collectors.toMap(IdCount::id, IdCount::count, Long::sum));
    }

    private static void verifyStageBelongsTo(Long visaTypeId, Stage stage) {
        if (!stage.getVisaType().getId().equals(visaTypeId)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "이 비자 종류의 단계를 선택해 주세요.");
        }
    }
}
