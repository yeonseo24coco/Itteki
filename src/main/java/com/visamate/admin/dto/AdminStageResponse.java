package com.visamate.admin.dto;

import com.visamate.visa.dto.StageAdminView;

public record AdminStageResponse(Long id, String name, int sortOrder, long taskTemplateCount) {

    public static AdminStageResponse of(StageAdminView view, long taskTemplateCount) {
        return new AdminStageResponse(view.id(), view.name(), view.sortOrder(), taskTemplateCount);
    }
}
