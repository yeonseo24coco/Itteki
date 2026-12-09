package com.visamate.visa.dto;

import com.visamate.user.entity.Region;
import com.visamate.visa.entity.Office;

import java.util.Comparator;
import java.util.List;

public record OfficeResponse(Long id, Long countryId, String name, String address, String phone, String websiteUrl,
                             List<Jurisdiction> jurisdictions) {

    public record Jurisdiction(String code, String label) {
    }

    /** office.country·jurisdictions는 로딩되어 있어야 한다. 관할은 Region 선언 순 */
    public static OfficeResponse from(Office office) {
        List<Jurisdiction> jurisdictions = office.getJurisdictions().stream()
                .sorted(Comparator.comparing(Region::ordinal))
                .map(region -> new Jurisdiction(region.name(), region.getLabel()))
                .toList();
        return new OfficeResponse(office.getId(), office.getCountry().getId(), office.getName(), office.getAddress(),
                office.getPhone(), office.getWebsiteUrl(), jurisdictions);
    }
}
