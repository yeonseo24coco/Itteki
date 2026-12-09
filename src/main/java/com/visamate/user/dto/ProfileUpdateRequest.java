package com.visamate.user.dto;

import com.visamate.user.entity.MilitaryStatus;
import com.visamate.user.entity.Region;

import java.time.LocalDate;

/**
 * 프로필 저장. 모든 값 nullable (null = 미입력으로 되돌림). 미래 생년월일은 서비스에서 막는다 (오늘 = Clock).
 */
public record ProfileUpdateRequest(
        LocalDate birthDate,
        Region residenceRegion,
        MilitaryStatus militaryStatus
) {
}
