package com.visamate.user.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 병역 상태. 미필자는 국외여행허가 관련 서류가 추가된다.
 */
@Getter
@RequiredArgsConstructor
public enum MilitaryStatus {
    NOT_APPLICABLE("해당 없음"),
    NOT_COMPLETED("미필"),
    COMPLETED("군필"),
    EXEMPT("면제");

    private final String label;
}
