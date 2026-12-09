package com.visamate.admin.dto;

import com.visamate.visa.dto.VisaTypeAdminView;

public record AdminVisaTypeResponse(Long id, String code, String name, String description, Long countryId,
                                    String countryName, boolean active, int sortOrder, long taskTemplateCount,
                                    long userVisaCount) {

    public static AdminVisaTypeResponse of(VisaTypeAdminView view, long taskTemplateCount) {
        return new AdminVisaTypeResponse(view.id(), view.code(), view.name(), view.description(), view.countryId(),
                view.countryName(), view.active(), view.sortOrder(), taskTemplateCount, view.userVisaCount());
    }
}
