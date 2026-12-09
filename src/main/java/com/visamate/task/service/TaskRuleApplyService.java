package com.visamate.task.service;

import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.entity.UserDocument;
import com.visamate.document.service.ChecklistService;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.dto.RuleApplyResponse;
import com.visamate.task.dto.RuleImpactResponse;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.entity.UserTask;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.task.repository.UserTaskRepository;
import com.visamate.user.entity.UserProfile;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 규칙(할 일 템플릿·서류 템플릿) 수정을 기존 사용자에게 수동으로 반영한다: 영향 미리보기(읽기 전용) → 적용.
 * 반영 대상은 이 템플릿으로 만든 <b>미완료</b> 할 일뿐이다 (완료·건너뛴 할 일은 그대로).
 * 규칙은 기존 로직과 같다:
 * - 마감일: DueDateCalculator + UserTask.reschedule() (끝난 할 일은 안 바뀜), 바뀐 비자마다 TaskScheduleChangedEvent
 * - 서류: UserTaskService.syncDocuments와 같다 — 활성이고 해당자 조건에 맞는 서류 템플릿은 추가,
 *   더 이상 해당 안 되는 서류는 사용자가 손대지 않은 것(UserDocument.isUntouched)만 제거 (제거 전 DocumentsRemovingEvent)
 * 신규 등록자는 UserTaskService.generate가 항상 현재 템플릿으로 만들므로 여기서 다루지 않는다.
 * 이 템플릿으로 아직 할 일이 만들어지지 않은 기존 비자에는 새 할 일을 만들지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskRuleApplyService {

    private final UserTaskRepository userTaskRepository;
    private final TaskTemplateRepository taskTemplateRepository;
    private final ChecklistService checklistService;
    private final DueDateCalculator dueDateCalculator;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    /** 읽기 전용: 데이터를 바꾸지 않는다 */
    public RuleImpactResponse preview(Long templateId) {
        Plan plan = plan(templateId);
        return new RuleImpactResponse(plan.items.size(),
                plan.items.stream().map(item -> item.task.getUserVisa().getUser().getId()).distinct().count(),
                plan.closedCount,
                plan.items.stream().filter(item -> item.dueChanged).count(),
                plan.items.stream().mapToLong(item -> item.toAdd.size()).sum(),
                plan.items.stream().mapToLong(item -> item.toRemove.size()).sum());
    }

    @Transactional
    public RuleApplyResponse apply(Long templateId) {
        Plan plan = plan(templateId);

        Set<Long> removingIds = plan.items.stream().flatMap(item -> item.toRemove.stream())
                .map(UserDocument::getId).collect(Collectors.toSet());
        if (!removingIds.isEmpty()) {
            // 삭제 전에 알림 등 서류를 참조하는 쪽이 링크를 끊게 한다
            eventPublisher.publishEvent(new DocumentsRemovingEvent(removingIds));
        }

        Map<Long, Set<Long>> rescheduledByVisa = new LinkedHashMap<>();
        long updatedTasks = 0;
        long added = 0;
        long removed = 0;
        for (Item item : plan.items) {
            boolean changed = false;
            if (item.dueChanged && item.task.reschedule(item.newDueDate)) {
                rescheduledByVisa.computeIfAbsent(item.task.getUserVisa().getId(), id -> new HashSet<>())
                        .add(item.task.getId());
                changed = true;
            }
            for (UserDocument document : item.toRemove) {
                item.task.removeDocument(document);
                removed++;
                changed = true;
            }
            for (DocumentTemplate template : item.toAdd) {
                item.task.addDocument(template);
                added++;
                changed = true;
            }
            if (changed) {
                updatedTasks++;
            }
        }
        rescheduledByVisa.forEach((userVisaId, taskIds) ->
                eventPublisher.publishEvent(new TaskScheduleChangedEvent(userVisaId, taskIds)));
        return new RuleApplyResponse(updatedTasks, added, removed, plan.closedCount);
    }

    private Plan plan(Long templateId) {
        TaskTemplate template = taskTemplateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TASK_TEMPLATE_NOT_FOUND));
        List<UserTask> tasks = userTaskRepository.findAllForRuleApply(templateId);

        List<UserTask> open = tasks.stream().filter(task -> !task.isClosed()).toList();
        long closedCount = tasks.size() - open.size();

        Set<Long> userIds = open.stream().map(task -> task.getUserVisa().getUser().getId())
                .collect(Collectors.toSet());
        Map<Long, UserProfile> profiles = userService.findProfiles(userIds);
        // 프로필 없이 조회하면 활성 서류 템플릿이 전부 나온다 → 사용자별 해당자 조건은 메모리에서 거른다
        List<DocumentTemplate> activeTemplates = checklistService
                .findApplicableByTaskTemplate(List.of(templateId), null).getOrDefault(templateId, List.of());

        List<Item> items = new ArrayList<>();
        for (UserTask task : open) {
            UserProfile profile = profiles.get(task.getUserVisa().getUser().getId());
            LocalDate newDue = dueDateCalculator.calculate(template, task.getUserVisa().getBaseDates());
            boolean dueChanged = !java.util.Objects.equals(task.getDueDate(), newDue);

            List<DocumentTemplate> applicable = activeTemplates.stream()
                    .filter(documentTemplate -> documentTemplate.appliesTo(profile)).toList();
            Set<Long> applicableIds = applicable.stream().map(DocumentTemplate::getId).collect(Collectors.toSet());
            Set<Long> existingIds = task.getDocuments().stream()
                    .map(document -> document.getDocumentTemplate().getId()).collect(Collectors.toSet());

            List<UserDocument> toRemove = task.getDocuments().stream()
                    .filter(document -> !applicableIds.contains(document.getDocumentTemplate().getId()))
                    .filter(UserDocument::isUntouched).toList();
            List<DocumentTemplate> toAdd = applicable.stream()
                    .filter(documentTemplate -> !existingIds.contains(documentTemplate.getId())).toList();
            items.add(new Item(task, newDue, dueChanged, toAdd, toRemove));
        }
        return new Plan(items, closedCount);
    }

    private record Item(UserTask task, LocalDate newDueDate, boolean dueChanged,
                        List<DocumentTemplate> toAdd, List<UserDocument> toRemove) {
    }

    private record Plan(List<Item> items, long closedCount) {
    }
}
