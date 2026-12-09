package com.visamate.visa.dto;

import com.visamate.user.entity.Region;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OfficeRequest(

        @NotNull(message = "국가를 선택해 주세요.")
        Long countryId,

        @NotBlank(message = "공관 이름을 입력해 주세요.")
        @Size(max = 100, message = "공관 이름은 100자 이하로 입력해 주세요.")
        String name,

        @Size(max = 300, message = "주소는 300자 이하로 입력해 주세요.")
        String address,

        @Size(max = 30, message = "전화번호는 30자 이하로 입력해 주세요.")
        String phone,

        @Size(max = 500, message = "웹사이트는 500자 이하로 입력해 주세요.")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "웹사이트는 http:// 또는 https://로 시작하는 주소여야 합니다.")
        String websiteUrl,

        /** Region 코드 (예: SEOUL). 비워도 된다 */
        List<Region> jurisdictions
) {
    public OfficeRequest {
        name = name == null ? null : name.strip();
        address = blankToNull(address);
        phone = blankToNull(phone);
        websiteUrl = blankToNull(websiteUrl);
        jurisdictions = jurisdictions == null ? List.of() : jurisdictions.stream().distinct().toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
