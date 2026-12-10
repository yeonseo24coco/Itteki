package com.itteki.document.dto;

import com.itteki.document.entity.ApplicantCondition;
import com.itteki.document.entity.DocumentTemplate;

public record AdminDocumentResponse(
        Long id,
        String name,
        String description,
        String issuer,
        Integer validityDays,
        String formVersion,
        ApplicantCondition applicantCondition,
        String applicantConditionLabel,
        boolean required,
        int sortOrder,
        boolean active
) {
    public static AdminDocumentResponse from(DocumentTemplate template) {
        return new AdminDocumentResponse(template.getId(), template.getName(), template.getDescription(),
                template.getIssuer(), template.getValidityDays(), template.getFormVersion(),
                template.getApplicantCondition(), template.getApplicantCondition().getLabel(),
                template.isRequired(), template.getSortOrder(), template.isActive());
    }
}
