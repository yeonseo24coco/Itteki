package com.visamate.visa.dto;

import com.visamate.visa.entity.Stage;

public record StageAdminView(Long id, Long visaTypeId, String name, int sortOrder) {

    public static StageAdminView of(Stage stage) {
        return new StageAdminView(stage.getId(), stage.getVisaType().getId(), stage.getName(), stage.getSortOrder());
    }
}
