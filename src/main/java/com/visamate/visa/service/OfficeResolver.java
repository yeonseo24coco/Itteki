package com.visamate.visa.service;

import com.visamate.user.entity.UserProfile;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Office;
import com.visamate.visa.repository.OfficeRepository;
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
