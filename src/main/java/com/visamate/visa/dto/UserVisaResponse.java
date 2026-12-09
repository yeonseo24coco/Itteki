package com.visamate.visa.dto;

import com.visamate.visa.entity.BaseDates;
import com.visamate.visa.entity.UserVisa;
import com.visamate.visa.entity.UserVisaStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record UserVisaResponse(
        Long id,
        Long visaTypeId,
        String visaTypeName,
        String countryName,
        String officeName,
        UserVisaStatus status,
        String statusLabel,
        BaseDatesResponse baseDates,
        LocalDateTime createdAt
) {

    /** visaType, country, office가 로딩된 상태(fetch join / EntityGraph)에서 호출한다. */
    public static UserVisaResponse from(UserVisa userVisa) {
        return new UserVisaResponse(
                userVisa.getId(),
                userVisa.getVisaType().getId(),
                userVisa.getVisaType().getName(),
                userVisa.getVisaType().getCountry().getName(),
                userVisa.getOffice() == null ? null : userVisa.getOffice().getName(),
                userVisa.getStatus(),
                userVisa.getStatus().getLabel(),
                BaseDatesResponse.from(userVisa.getBaseDates()),
                userVisa.getCreatedAt());
    }

    public record BaseDatesResponse(LocalDate departureDate, LocalDate entryDate,
                                    LocalDate moveInDate, LocalDate residenceExpiryDate) {

        static BaseDatesResponse from(BaseDates dates) {
            return new BaseDatesResponse(dates.getDepartureDate(), dates.getEntryDate(),
                    dates.getMoveInDate(), dates.getResidenceExpiryDate());
        }
    }
}
