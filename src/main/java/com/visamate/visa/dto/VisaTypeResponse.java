package com.visamate.visa.dto;

import com.visamate.visa.entity.VisaType;

public record VisaTypeResponse(Long id, String code, String name, String description,
                               String countryCode, String countryName) {

    public static VisaTypeResponse from(VisaType visaType) {
        return new VisaTypeResponse(visaType.getId(), visaType.getCode(), visaType.getName(),
                visaType.getDescription(), visaType.getCountry().getCode(), visaType.getCountry().getName());
    }
}
