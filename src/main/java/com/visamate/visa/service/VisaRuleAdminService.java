package com.visamate.visa.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.visa.dto.AdminCountryResponse;
import com.visamate.visa.dto.OfficeRequest;
import com.visamate.visa.dto.OfficeResponse;
import com.visamate.visa.dto.PeriodRequest;
import com.visamate.visa.dto.PeriodResponse;
import com.visamate.visa.dto.StageAdminView;
import com.visamate.visa.dto.StageRequest;
import com.visamate.visa.dto.VisaTypeAdminView;
import com.visamate.visa.dto.VisaTypeCreateRequest;
import com.visamate.visa.dto.VisaTypeUpdateRequest;
import com.visamate.visa.entity.ApplicationPeriod;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Office;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.ApplicationPeriodRepository;
import com.visamate.visa.repository.CountryRepository;
import com.visamate.visa.repository.OfficeRepository;
import com.visamate.visa.repository.StageRepository;
import com.visamate.visa.repository.UserVisaRepository;
import com.visamate.visa.repository.VisaTypeRepository;
import com.visamate.visa.repository.VisaTypeUserCount;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 비자 규칙 관리 (관리자): 비자 종류·단계·접수 기간·공관.
 * 삭제 대신 비활성화한다 (사용자 데이터가 참조). task 모듈 소관 값(할 일 템플릿 수)은 admin이 합친다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VisaRuleAdminService {

    private final CountryRepository countryRepository;
    private final VisaTypeRepository visaTypeRepository;
    private final StageRepository stageRepository;
    private final ApplicationPeriodRepository periodRepository;
    private final OfficeRepository officeRepository;
    private final UserVisaRepository userVisaRepository;

    // ---- 국가 ----

    public List<AdminCountryResponse> getCountries() {
        return countryRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(Country::getId))
                .map(country -> new AdminCountryResponse(country.getId(), country.getCode(), country.getName()))
                .toList();
    }

    // ---- 비자 종류 ----

    public List<VisaTypeAdminView> getVisaTypes() {
        Map<Long, Long> counts = userVisaRepository.countAllByVisaType().stream()
                .collect(Collectors.toMap(VisaTypeUserCount::visaTypeId, VisaTypeUserCount::count));
        return visaTypeRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(type -> VisaTypeAdminView.of(type, counts.getOrDefault(type.getId(), 0L)))
                .toList();
    }

    public VisaTypeAdminView getVisaType(Long id) {
        VisaType visaType = getVisaTypeEntity(id);
        return VisaTypeAdminView.of(visaType, userVisaRepository.countByVisaTypeId(id));
    }

    /** 다른 모듈(source·task)이 연관관계를 걸 때 쓰는 엔티티 조회 (비활성 포함, 국가 로딩) */
    public VisaType getVisaTypeEntity(Long id) {
        return visaTypeRepository.findWithCountryById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.VISA_TYPE_NOT_FOUND));
    }

    @Transactional
    public VisaTypeAdminView createVisaType(VisaTypeCreateRequest request) {
        if (visaTypeRepository.existsByCode(request.code())) {
            throw new BusinessException(ErrorCode.DUPLICATE_VISA_CODE);
        }
        Country country = countryRepository.findById(request.countryId())
                .orElseThrow(() -> new BusinessException(ErrorCode.COUNTRY_NOT_FOUND));
        VisaType visaType = visaTypeRepository.save(VisaType.create(country, request.code(), request.name(),
                request.description(), request.sortOrder()));
        return VisaTypeAdminView.of(visaType, 0);
    }

    @Transactional
    public VisaTypeAdminView updateVisaType(Long id, VisaTypeUpdateRequest request) {
        VisaType visaType = getVisaTypeEntity(id);
        visaType.update(request.name(), request.description(), request.sortOrder());
        visaTypeRepository.flush();
        return VisaTypeAdminView.of(visaType, userVisaRepository.countByVisaTypeId(id));
    }

    @Transactional
    public VisaTypeAdminView setVisaTypeActive(Long id, boolean active) {
        VisaType visaType = getVisaTypeEntity(id);
        if (active) {
            visaType.activate();
        } else {
            visaType.deactivate();
        }
        visaTypeRepository.flush();
        return VisaTypeAdminView.of(visaType, userVisaRepository.countByVisaTypeId(id));
    }

    // ---- 단계 ----

    public List<StageAdminView> getStages(Long visaTypeId) {
        getVisaTypeEntity(visaTypeId);
        return stageRepository.findByVisaTypeIdOrderBySortOrder(visaTypeId).stream()
                .map(StageAdminView::of).toList();
    }

    public Stage getStageEntity(Long id) {
        return stageRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAGE_NOT_FOUND));
    }

    public StageAdminView getStage(Long id) {
        return StageAdminView.of(getStageEntity(id));
    }

    @Transactional
    public StageAdminView createStage(Long visaTypeId, StageRequest request) {
        VisaType visaType = getVisaTypeEntity(visaTypeId);
        return StageAdminView.of(stageRepository.save(Stage.create(visaType, request.name(), request.sortOrder())));
    }

    @Transactional
    public StageAdminView updateStage(Long id, StageRequest request) {
        Stage stage = getStageEntity(id);
        stage.update(request.name(), request.sortOrder());
        stageRepository.flush();
        return StageAdminView.of(stage);
    }

    /** 할 일 템플릿이 없는지는 호출 측(admin)이 task 모듈에 확인한 뒤 부른다 */
    @Transactional
    public void deleteStage(Long id) {
        stageRepository.delete(getStageEntity(id));
    }

    // ---- 접수 기간 ----

    public List<PeriodResponse> getPeriods(Long visaTypeId) {
        getVisaTypeEntity(visaTypeId);
        return periodRepository.findByVisaTypeIdOrderByApplicationYearDescRoundNoAsc(visaTypeId).stream()
                .map(PeriodResponse::from).toList();
    }

    @Transactional
    public PeriodResponse createPeriod(Long visaTypeId, PeriodRequest request) {
        VisaType visaType = getVisaTypeEntity(visaTypeId);
        if (periodRepository.existsByVisaTypeIdAndApplicationYearAndRoundNo(
                visaTypeId, request.applicationYear(), request.roundNo())) {
            throw new BusinessException(ErrorCode.DUPLICATE_PERIOD);
        }
        return PeriodResponse.from(periodRepository.save(ApplicationPeriod.create(visaType,
                request.applicationYear(), request.roundNo(), request.startDate(), request.endDate(),
                request.note())));
    }

    public PeriodResponse getPeriod(Long id) {
        return PeriodResponse.from(getPeriodEntity(id));
    }

    @Transactional
    public PeriodResponse updatePeriod(Long id, PeriodRequest request) {
        ApplicationPeriod period = getPeriodEntity(id);
        if (periodRepository.existsByVisaTypeIdAndApplicationYearAndRoundNoAndIdNot(
                period.getVisaType().getId(), request.applicationYear(), request.roundNo(), id)) {
            throw new BusinessException(ErrorCode.DUPLICATE_PERIOD);
        }
        period.update(request.applicationYear(), request.roundNo(), request.startDate(), request.endDate(),
                request.note());
        periodRepository.flush();
        return PeriodResponse.from(period);
    }

    @Transactional
    public void deletePeriod(Long id) {
        periodRepository.delete(getPeriodEntity(id));
    }

    private ApplicationPeriod getPeriodEntity(Long id) {
        return periodRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.PERIOD_NOT_FOUND));
    }

    // ---- 공관 ----

    public List<OfficeResponse> getOffices() {
        return officeRepository.findAllByOrderByIdAsc().stream().map(OfficeResponse::from).toList();
    }

    public OfficeResponse getOffice(Long id) {
        return OfficeResponse.from(getOfficeEntity(id));
    }

    @Transactional
    public OfficeResponse createOffice(OfficeRequest request) {
        Country country = getCountry(request.countryId());
        verifyNoJurisdictionConflict(country.getId(), request.jurisdictions(), -1L);
        Office office = Office.create(country, request.name(), request.address(), request.phone(),
                request.websiteUrl());
        office.changeJurisdictions(new HashSet<>(request.jurisdictions()));
        return OfficeResponse.from(officeRepository.save(office));
    }

    @Transactional
    public OfficeResponse updateOffice(Long id, OfficeRequest request) {
        Office office = getOfficeEntity(id);
        Country country = getCountry(request.countryId());
        verifyNoJurisdictionConflict(country.getId(), request.jurisdictions(), id);
        office.update(country, request.name(), request.address(), request.phone(), request.websiteUrl());
        office.changeJurisdictions(new HashSet<>(request.jurisdictions()));
        officeRepository.flush();
        return OfficeResponse.from(office);
    }

    private Office getOfficeEntity(Long id) {
        return officeRepository.findWithJurisdictionsById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.OFFICE_NOT_FOUND));
    }

    private Country getCountry(Long id) {
        return countryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.COUNTRY_NOT_FOUND));
    }

    /** 거주지 → 관할 공관은 지역당 한 곳만 있어야 OfficeResolver가 하나로 정한다 */
    private void verifyNoJurisdictionConflict(Long countryId, List<com.visamate.user.entity.Region> regions,
                                              Long excludeOfficeId) {
        Set<com.visamate.user.entity.Region> unique = new HashSet<>(regions);
        if (!unique.isEmpty()
                && officeRepository.countConflictingJurisdictions(countryId, unique, excludeOfficeId) > 0) {
            throw new BusinessException(ErrorCode.JURISDICTION_CONFLICT);
        }
    }
}
