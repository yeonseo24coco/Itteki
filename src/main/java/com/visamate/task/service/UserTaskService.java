package com.visamate.task.service;

import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.entity.UserDocument;
import com.visamate.document.service.ChecklistService;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.dto.TimelineResponse;
import com.visamate.task.dto.TimelineResponse.StageGroup;
import com.visamate.task.dto.UserTaskResponse;
import com.visamate.task.entity.TaskStatus;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.entity.UserTask;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.task.repository.UserTaskRepository;
import com.visamate.user.entity.UserProfile;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.UserVisa;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 할 일 자동 생성·기한 재계산·타임라인 조회·상태 변경.
 * 이 서비스는 visa 모듈 서비스를 호출하지 않는다 (visa → task 한 방향 의존).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserTaskService {

    private static final Set<TaskStatus> CLOSED = EnumSet.of(TaskStatus.DONE, TaskStatus.SKIPPED);

    private final UserTaskRepository userTaskRepository;
    private final TaskTemplateRepository taskTemplateRepository;
    private final ChecklistService checklistService;
    private final DueDateCalculator dueDateCalculator;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * 비자 종류의 템플릿으로 할 일과 하위 서류를 만든다.
     * 쿼리: 할 일 템플릿 1번 + 서류 템플릿 IN 1번, 저장은 UserTask cascade로 서류까지 함께.
     *
     * @param profile 서류 해당자 판정용. 없으면 조건부 서류도 포함한다.
     * @return 생성한 할 일 수
     */
    @Transactional
    public int generate(UserVisa userVisa, UserProfile profile) {
        List<TaskTemplate> templates = taskTemplateRepository.findActiveByVisaTypeId(userVisa.getVisaType().getId());
        Map<Long, List<DocumentTemplate>> documentsByTask = checklistService.findApplicableByTaskTemplate(
                templates.stream().map(TaskTemplate::getId).toList(), profile);

        List<UserTask> tasks = new ArrayList<>(templates.size());
        for (TaskTemplate template : templates) {
            UserTask task = UserTask.create(userVisa, template,
                    dueDateCalculator.calculate(template, userVisa.getBaseDates()));
            documentsByTask.getOrDefault(template.getId(), List.of()).forEach(task::addDocument);
            tasks.add(task);
        }
        userTaskRepository.saveAll(tasks);
        eventPublisher.publishEvent(new TaskScheduleChangedEvent(userVisa.getId(), Set.of()));
        return tasks.size();
    }

    /**
     * 기준일이 바뀌었을 때 미완료 할 일의 마감일을 다시 계산한다 (변경 감지로 update).
     * 완료·건너뛴 할 일은 대상에서 빠지고, UserTask.reschedule()도 한 번 더 막는다.
     * 마감일이 바뀐 할 일이 있으면 TaskScheduleChangedEvent로 알림 정리·재생성을 맡긴다.
     */
    @Transactional
    public void recalculateDueDates(UserVisa userVisa) {
        Set<Long> rescheduled = new HashSet<>();
        for (UserTask task : userTaskRepository.findOpenByUserVisaId(userVisa.getId(), CLOSED)) {
            if (task.reschedule(dueDateCalculator.calculate(task.getTaskTemplate(), userVisa.getBaseDates()))) {
                rescheduled.add(task.getId());
            }
        }
        if (!rescheduled.isEmpty()) {
            eventPublisher.publishEvent(new TaskScheduleChangedEvent(userVisa.getId(), rescheduled));
        }
    }

    /**
     * 프로필이 바뀌었을 때 서류 목록을 다시 맞춘다.
     * - 새로 해당되는 서류 템플릿은 할 일에 추가 (이미 있으면 건너뜀)
     * - 더 이상 해당 안 되는 서류는 사용자가 손대지 않은 것(UserDocument.isUntouched)만 삭제 (orphanRemoval).
     *   삭제 직전 DocumentsRemovingEvent를 발행한다
     * 쿼리: 할 일 + 서류 fetch join 1번 + 서류 템플릿 IN 1번.
     */
    @Transactional
    public void syncDocuments(UserVisa userVisa, UserProfile profile) {
        List<UserTask> tasks = userTaskRepository.findTimeline(userVisa.getId());
        Map<Long, List<DocumentTemplate>> applicableByTask = checklistService.findApplicableByTaskTemplate(
                tasks.stream().map(task -> task.getTaskTemplate().getId()).distinct().toList(), profile);

        Map<UserTask, List<UserDocument>> removals = new LinkedHashMap<>();
        for (UserTask task : tasks) {
            List<DocumentTemplate> applicable = applicableByTask.getOrDefault(task.getTaskTemplate().getId(), List.of());
            Set<Long> applicableIds = applicable.stream().map(DocumentTemplate::getId).collect(Collectors.toSet());
            Set<Long> existingIds = task.getDocuments().stream()
                    .map(document -> document.getDocumentTemplate().getId())
                    .collect(Collectors.toSet());

            List<UserDocument> toRemove = task.getDocuments().stream()
                    .filter(document -> !applicableIds.contains(document.getDocumentTemplate().getId()))
                    .filter(UserDocument::isUntouched)
                    .toList();
            if (!toRemove.isEmpty()) {
                removals.put(task, toRemove);
            }
            applicable.stream()
                    .filter(template -> !existingIds.contains(template.getId()))
                    .forEach(task::addDocument);
        }

        if (removals.isEmpty()) {
            return;
        }
        // 삭제 전에 알림 등 서류를 참조하는 쪽이 링크를 끊게 한다 (FK·영속성 컨텍스트 참조 문제 방지)
        eventPublisher.publishEvent(new DocumentsRemovingEvent(removals.values().stream()
                .flatMap(List::stream).map(UserDocument::getId).collect(Collectors.toSet())));
        removals.forEach((task, documents) -> documents.forEach(task::removeDocument));
    }

    /**
     * 타임라인. 소유자 확인은 호출 측(컨트롤러 → UserVisaService.verifyOwner)이 먼저 한다.
     */
    public TimelineResponse getTimeline(Long userVisaId) {
        LocalDate today = LocalDate.now(clock);
        List<UserTask> tasks = userTaskRepository.findTimeline(userVisaId);

        // 쿼리가 단계·템플릿 순으로 정렬되어 있으므로 순서를 유지하며 묶는다
        Map<Stage, List<UserTaskResponse>> grouped = new LinkedHashMap<>();
        for (UserTask task : tasks) {
            grouped.computeIfAbsent(task.getTaskTemplate().getStage(), stage -> new ArrayList<>())
                    .add(UserTaskResponse.from(task, today));
        }
        List<StageGroup> stages = grouped.entrySet().stream()
                .map(e -> new StageGroup(e.getKey().getId(), e.getKey().getName(), e.getValue()))
                .toList();
        int closed = (int) tasks.stream().filter(UserTask::isClosed).count();
        return new TimelineResponse(userVisaId, tasks.size(), closed, stages);
    }

    /**
     * 알림 생성기용: 마감일이 dueDates 중 하나인 미완료 할 일 (비자·사용자·비자 종류·템플릿 함께 로딩).
     *
     * @param userVisaId null이면 전체 사용자
     */
    public List<UserTask> findOpenDueOn(Collection<LocalDate> dueDates, Long userVisaId) {
        return userTaskRepository.findOpenDueOn(dueDates, userVisaId, CLOSED);
    }

    @Transactional
    public UserTaskResponse changeStatus(Long userId, Long taskId, TaskStatus status) {
        UserTask task = userTaskRepository.findOwned(taskId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TASK_NOT_FOUND));
        boolean wasClosed = task.isClosed();
        switch (status) {
            case TODO -> task.reopen();
            case IN_PROGRESS -> {
                task.reopen();
                task.start();
            }
            case DONE -> task.complete(LocalDateTime.now(clock));
            case SKIPPED -> task.skip();
        }
        if (task.isClosed()) {
            eventPublisher.publishEvent(new TaskClosedEvent(task.getId()));
        } else if (wasClosed) {
            // 다시 열린 할 일은 오늘 해당하는 알림을 다시 받을 수 있다
            eventPublisher.publishEvent(new TaskScheduleChangedEvent(task.getUserVisa().getId(), Set.of()));
        }
        return UserTaskResponse.from(task, LocalDate.now(clock));
    }

    /**
     * 홈 화면용: 타임라인과 같은 fetch join(할 일 + 템플릿 + 단계 + 서류)으로 한 비자의 할 일 전체를 가져온다 (쿼리 1번).
     * 소유자 확인은 호출 측이 한다.
     */
    public List<UserTask> findTimelineTasks(Long userVisaId) {
        return userTaskRepository.findTimeline(userVisaId);
    }
}
