package com.itteki.admin.dto;

import com.itteki.visa.dto.StageAdminView;

public record AdminStageResponse(Long id, String name, int sortOrder, long taskTemplateCount) {

    public static AdminStageResponse of(StageAdminView view, long taskTemplateCount) {
        return new AdminStageResponse(view.id(), view.name(), view.sortOrder(), taskTemplateCount);
    }
}
