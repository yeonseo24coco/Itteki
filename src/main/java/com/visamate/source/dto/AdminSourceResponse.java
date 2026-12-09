package com.visamate.source.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.visamate.source.entity.OfficialSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 관리자용 공식 문서. 목록에서는 content가 빠진다 (contentLength만) */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminSourceResponse(
        Long id,
        String title,
        String url,
        String publisher,
        Long visaTypeId,
        String visaTypeName,
        LocalDate retrievedOn,
        boolean active,
        boolean sample,
        int contentLength,
        LocalDateTime updatedAt,
        String content
) {
    public static final String SAMPLE_PREFIX = "[샘플]";

    /** visaType은 로딩되어 있어야 한다 (fetch join) */
    public static AdminSourceResponse of(OfficialSource source, boolean withContent) {
        return new AdminSourceResponse(source.getId(), source.getTitle(), source.getUrl(), source.getPublisher(),
                source.getVisaType() == null ? null : source.getVisaType().getId(),
                source.getVisaType() == null ? null : source.getVisaType().getName(),
                source.getRetrievedOn(), source.isActive(), source.getTitle().startsWith(SAMPLE_PREFIX),
                source.getContent().length(), source.getUpdatedAt(), withContent ? source.getContent() : null);
    }
}
