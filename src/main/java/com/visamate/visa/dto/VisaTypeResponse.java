package com.visamate.visa.dto;

import com.visamate.visa.entity.VisaType;

import java.util.List;

/** baseDateTypes: 이 비자의 할 일이 쓰는 기준일 종류 (고정 순서, 없으면 빈 배열) */
public record VisaTypeResponse(Long id, String code, String name, String description,
                               String countryCode, String countryName, List<String> baseDateTypes) {

    public static VisaTypeResponse from(VisaType visaType, List<String> baseDateTypes) {
        return new VisaTypeResponse(visaType.getId(), visaType.getCode(), visaType.getName(),
                visaType.getDescription(), visaType.getCountry().getCode(), visaType.getCountry().getName(),
                baseDateTypes);
    }
}
