package com.itteki.task.dto;

import com.itteki.document.dto.AdminDocumentResponse;
import com.itteki.task.entity.TaskTemplate;
import com.itteki.visa.entity.BaseDateType;

import java.util.List;

public record TaskTemplateAdminResponse(
        Long id,
        Long stageId,
        String stageName,
        String title,
        String description,
        BaseDateType baseDateType,
        String baseDateLabel,
        Integer offsetDays,
        int sortOrder,
        boolean dueRuleOfficial,
        String sourceUrl,
        boolean active,
        long userTaskCount,
        List<AdminDocumentResponse> documents
) {
    /** template.stage는 로딩되어 있어야 한다 */
    public static TaskTemplateAdminResponse of(TaskTemplate template, long userTaskCount,
                                               List<AdminDocumentResponse> documents) {
        BaseDateType type = template.getBaseDateType();
        return new TaskTemplateAdminResponse(template.getId(), template.getStage().getId(),
                template.getStage().getName(), template.getTitle(), template.getDescription(), type,
                type == null ? null : type.getLabel(), template.getOffsetDays(), template.getSortOrder(),
                template.isDueRuleOfficial(), template.getSourceUrl(), template.isActive(), userTaskCount, documents);
    }
}
