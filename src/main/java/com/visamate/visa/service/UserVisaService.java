package com.visamate.visa.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.service.UserTaskService;
import com.visamate.user.entity.User;
import com.visamate.user.entity.UserProfile;
import com.visamate.user.service.UserService;
import com.visamate.visa.dto.BaseDatesRequest;
import com.visamate.visa.dto.UserVisaCreateRequest;
import com.visamate.visa.dto.UserVisaResponse;
import com.visamate.visa.dto.VisaStatsResponse;
import com.visamate.visa.entity.BaseDates;
import com.visamate.visa.entity.UserVisa;
import com.visamate.visa.entity.UserVisaStatus;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.UserVisaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 내 비자 등록·조회·기준일 변경.
 * 할 일 생성·재계산은 task 모듈(UserTaskService)에 맡긴다 — 이 서비스는 호출만 한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserVisaService {

    private final UserVisaRepository userVisaRepository;
    private final VisaTypeService visaTypeService;
    private final OfficeResolver officeResolver;
    private final UserService userService;
    private final UserTaskService userTaskService;

    /**
     * 비자 등록 → 관할 공관 지정 → 템플릿으로 할 일·서류 일괄 생성. 하나의 트랜잭션.
     */
    @Transactional
    public UserVisaResponse register(Long userId, UserVisaCreateRequest request) {
        User user = userService.getUserEntity(userId);
        VisaType visaType = visaTypeService.getActiveEntity(request.visaTypeId());
        UserProfile profile = userService.findProfile(userId).orElse(null);

        BaseDates baseDates = request.baseDates() == null ? BaseDates.empty() : request.baseDates().toBaseDates();
        UserVisa userVisa = UserVisa.create(user, visaType,
                officeResolver.resolve(visaType.getCountry(), profile).orElse(null), baseDates);
        userVisaRepository.save(userVisa);

        userTaskService.generate(userVisa, profile);
        return toResponse(userVisa);
    }

    public List<UserVisaResponse> getMyVisas(Long userId) {
        List<UserVisa> visas = userVisaRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<Long, List<String>> baseDateTypes = visaTypeService.baseDateTypesByVisaType(
                visas.stream().map(v -> v.getVisaType().getId()).collect(Collectors.toSet()));
        return visas.stream()
                .map(v -> UserVisaResponse.from(v, baseDateTypes.getOrDefault(v.getVisaType().getId(), List.of())))
                .toList();
    }

    private UserVisaResponse toResponse(UserVisa userVisa) {
        Long visaTypeId = userVisa.getVisaType().getId();
        return UserVisaResponse.from(userVisa,
                visaTypeService.baseDateTypesByVisaType(List.of(visaTypeId)).getOrDefault(visaTypeId, List.of()));
    }

    public UserVisaResponse getMyVisa(Long userId, Long userVisaId) {
        return toResponse(getOwned(userId, userVisaId));
    }

    /**
     * 기준일 변경. 실제로 바뀐 경우에만 미완료 할 일의 마감일을 다시 계산한다.
     */
    @Transactional
    public UserVisaResponse changeBaseDates(Long userId, Long userVisaId, BaseDatesRequest request) {
        UserVisa userVisa = getOwned(userId, userVisaId);
        if (userVisa.changeBaseDates(request.toBaseDates())) {
            userTaskService.recalculateDueDates(userVisa);
        }
        return toResponse(userVisa);
    }

    /**
     * 프로필 변경 반영 (UserProfileChangeListener에서 호출).
     * - 모든 내 비자: 해당자 조건에 맞게 서류 추가·미준비 서류 삭제 (UserTaskService.syncDocuments)
     * - 신청 준비(PREPARING) 중인 비자만 관할 공관 재지정. 이미 신청한 비자는 접수한 공관을 유지한다.
     */
    @Transactional
    public void applyProfileChange(Long userId) {
        UserProfile profile = userService.findProfile(userId).orElse(null);
        for (UserVisa userVisa : userVisaRepository.findByUserIdOrderByCreatedAtDesc(userId)) {
            if (userVisa.getStatus() == UserVisaStatus.PREPARING) {
                userVisa.assignOffice(officeResolver.resolve(userVisa.getVisaType().getCountry(), profile).orElse(null));
            }
            userTaskService.syncDocuments(userVisa, profile);
        }
    }

    /** 다른 모듈(task 컨트롤러 등)이 소유자 확인에 쓴다. 남의 비자면 404. */
    public void verifyOwner(Long userId, Long userVisaId) {
        getOwned(userId, userVisaId);
    }

    /** 다른 모듈(ai 글 초안 등)이 연관관계를 걸 때 쓰는 엔티티 조회. 남의 비자면 404 */
    public UserVisa getOwnedEntity(Long userId, Long userVisaId) {
        return getOwned(userId, userVisaId);
    }

    private UserVisa getOwned(Long userId, Long userVisaId) {
        return userVisaRepository.findByIdAndUserId(userVisaId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VISA_NOT_FOUND));
    }

    /** 홈 화면용: 가장 최근에 등록한 내 비자 (비자 종류·국가 로딩). 없으면 empty */
    public Optional<UserVisa> findLatestEntity(Long userId) {
        return userVisaRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(userId);
    }

    /** 관리자 대시보드: 전체 등록 비자 수 + 종류별 수 (COUNT·GROUP BY 쿼리 2번) */
    public VisaStatsResponse getStats() {
        return new VisaStatsResponse(userVisaRepository.count(), userVisaRepository.countByVisaType());
    }
}
