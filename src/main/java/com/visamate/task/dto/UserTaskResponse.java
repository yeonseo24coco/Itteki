package com.visamate.task.dto;

import com.visamate.document.dto.UserDocumentResponse;
import com.visamate.task.entity.TaskStatus;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.entity.UserTask;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public record UserTaskResponse(
        Long id,
        /** 할 일 템플릿 id. 꿀팁·일본어 표현을 별도 API(taskTemplateIds)로 묶어 조회할 때 쓴다 */
        Long taskTemplateId,
        String title,
        String description,
        TaskStatus status,
        LocalDate dueDate,
        /** 오늘부터 마감까지 남은 일수 (음수 = 지남). 기한 미정이면 null */
        Long daysLeft,
        boolean overdue,
        /** "출국일 60일 전" 같은 기한 규칙 설명. 기한 없는 할 일이면 null */
        String dueRule,
        /** 기한 규칙은 있지만 기준일을 아직 입력하지 않아 기한이 미정인 경우, 필요한 기준일 이름 */
        String missingBaseDate,
        /** 기한 규칙이 공식 근거가 있는 기한이면 true, 권장 일정이면 false */
        boolean dueRuleOfficial,
        /** 할 일의 근거가 되는 공식 페이지. 없으면 null */
        String sourceUrl,
        List<UserDocumentResponse> documents
) {

    /** 날짜 계산(D-day)은 서버에서 한다. today는 Clock에서 받는다. */
    public static UserTaskResponse from(UserTask task, LocalDate today) {
        TaskTemplate template = task.getTaskTemplate();
        LocalDate due = task.getDueDate();
        boolean hasRule = template.hasDueDateRule();
        return new UserTaskResponse(
                task.getId(),
                template.getId(),
                template.getTitle(),
                template.getDescription(),
                task.getStatus(),
                due,
                due == null ? null : ChronoUnit.DAYS.between(today, due),
                task.isOverdue(today),
                hasRule ? describeRule(template) : null,
                hasRule && due == null ? template.getBaseDateType().getLabel() : null,
                template.isDueRuleOfficial(),
                template.getSourceUrl(),
                task.getDocuments().stream().map(d -> UserDocumentResponse.from(d, today)).toList());
    }

    private static String describeRule(TaskTemplate template) {
        int offset = template.getOffsetDays();
        String base = template.getBaseDateType().getLabel();
        if (offset == 0) {
            return base + " 당일";
        }
        return offset < 0 ? base + " " + (-offset) + "일 전" : base + " 후 " + offset + "일 이내";
    }
}
