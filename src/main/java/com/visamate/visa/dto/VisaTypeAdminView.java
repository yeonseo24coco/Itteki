package com.visamate.visa.dto;

import com.visamate.visa.entity.VisaType;

/** 관리자용 비자 종류 (할 일 템플릿 수는 task 모듈 소관이라 admin이 합친다) */
public record VisaTypeAdminView(Long id, String code, String name, String description, Long countryId,
                                String countryName, boolean active, int sortOrder, long userVisaCount) {

    /** visaType.country는 로딩되어 있어야 한다 */
    public static VisaTypeAdminView of(VisaType visaType, long userVisaCount) {
        return new VisaTypeAdminView(visaType.getId(), visaType.getCode(), visaType.getName(),
                visaType.getDescription(), visaType.getCountry().getId(), visaType.getCountry().getName(),
                visaType.isActive(), visaType.getSortOrder(), userVisaCount);
    }
}
