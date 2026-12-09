package com.visamate.visa.dto;

import com.visamate.visa.entity.BaseDates;
import com.visamate.visa.entity.UserVisa;
import com.visamate.visa.entity.UserVisaStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record UserVisaResponse(
        Long id,
        Long visaTypeId,
        String visaTypeName,
        String countryName,
        String officeName,
        UserVisaStatus status,
        String statusLabel,
        BaseDatesResponse baseDates,
        List<String> baseDateTypes,
        LocalDateTime createdAt
) {

    /** baseDateTypes: 이 비자 종류의 할 일이 쓰는 기준일 종류. visaType, country, office가 로딩된 상태(fetch join / EntityGraph)에서 호출한다. */
    public static UserVisaResponse from(UserVisa userVisa, List<String> baseDateTypes) {
        return new UserVisaResponse(
                userVisa.getId(),
                userVisa.getVisaType().getId(),
                userVisa.getVisaType().getName(),
                userVisa.getVisaType().getCountry().getName(),
                userVisa.getOffice() == null ? null : userVisa.getOffice().getName(),
                userVisa.getStatus(),
                userVisa.getStatus().getLabel(),
                BaseDatesResponse.from(userVisa.getBaseDates()),
                baseDateTypes,
                userVisa.getCreatedAt());
    }

    public record BaseDatesResponse(LocalDate departureDate, LocalDate entryDate,
                                    LocalDate moveInDate, LocalDate residenceExpiryDate,
                                    LocalDate startDate) {

        static BaseDatesResponse from(BaseDates dates) {
            return new BaseDatesResponse(dates.getDepartureDate(), dates.getEntryDate(),
                    dates.getMoveInDate(), dates.getResidenceExpiryDate(), dates.getStartDate());
        }
    }
}
