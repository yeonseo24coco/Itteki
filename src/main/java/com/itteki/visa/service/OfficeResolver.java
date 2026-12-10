package com.itteki.visa.service;

import com.itteki.user.entity.UserProfile;
import com.itteki.visa.entity.Country;
import com.itteki.visa.entity.Office;
import com.itteki.visa.repository.OfficeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 거주지(프로필)로 비자를 접수할 관할 공관을 정한다. 거주지를 모르면 비워 둔다.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OfficeResolver {

    private final OfficeRepository officeRepository;

    public Optional<Office> resolve(Country country, UserProfile profile) {
        if (profile == null || profile.getResidenceRegion() == null) {
            return Optional.empty();
        }
        return officeRepository.findByCountryAndRegion(country.getId(), profile.getResidenceRegion());
    }
}
