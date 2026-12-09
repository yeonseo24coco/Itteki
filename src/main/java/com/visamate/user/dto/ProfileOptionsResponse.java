package com.visamate.user.dto;

import com.visamate.user.entity.MilitaryStatus;
import com.visamate.user.entity.Region;

import java.util.Arrays;
import java.util.List;

/** 프로필 화면 선택지. enum 선언 순서 그대로 */
public record ProfileOptionsResponse(List<Option> regions, List<Option> militaryStatuses) {

    public record Option(String code, String label) {
    }

    public static ProfileOptionsResponse create() {
        return new ProfileOptionsResponse(
                Arrays.stream(Region.values()).map(r -> new Option(r.name(), r.getLabel())).toList(),
                Arrays.stream(MilitaryStatus.values()).map(m -> new Option(m.name(), m.getLabel())).toList());
    }
}
