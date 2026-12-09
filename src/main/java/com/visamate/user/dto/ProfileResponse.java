package com.visamate.user.dto;

import com.visamate.user.entity.MilitaryStatus;
import com.visamate.user.entity.Region;
import com.visamate.user.entity.UserProfile;

import java.time.LocalDate;

public record ProfileResponse(
        LocalDate birthDate,
        Region residenceRegion,
        String residenceRegionLabel,
        MilitaryStatus militaryStatus,
        String militaryStatusLabel
) {

    /** 프로필이 없으면 모든 값이 null */
    public static ProfileResponse from(UserProfile profile) {
        if (profile == null) {
            return new ProfileResponse(null, null, null, null, null);
        }
        Region region = profile.getResidenceRegion();
        MilitaryStatus military = profile.getMilitaryStatus();
        return new ProfileResponse(
                profile.getBirthDate(),
                region,
                region == null ? null : region.getLabel(),
                military,
                military == null ? null : military.getLabel());
    }
}
