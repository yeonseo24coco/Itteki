package com.visamate.user.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.user.dto.ProfileResponse;
import com.visamate.user.dto.ProfileUpdateRequest;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.dto.UserStatsResponse;
import com.visamate.user.entity.User;
import com.visamate.user.entity.UserProfile;
import com.visamate.user.repository.UserProfileRepository;
import com.visamate.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * 회원가입. 회원과 빈 프로필을 함께 만든다 (프로필은 비자 등록 전에 채운다).
     */
    @Transactional
    public UserResponse signup(SignupRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        User user = User.create(email, passwordEncoder.encode(request.password()), request.nickname());
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // existsByEmail 확인과 저장 사이에 같은 이메일로 동시에 가입한 경우 (email 유니크 제약)
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        userProfileRepository.save(UserProfile.create(user));
        return UserResponse.from(user);
    }

    public UserResponse getUser(Long userId) {
        return userRepository.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    /** 다른 모듈(visa 등)이 연관관계를 걸 때 쓰는 엔티티 조회 */
    public User getUserEntity(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    public Optional<UserProfile> findProfile(Long userId) {
        return userProfileRepository.findById(userId);
    }

    /** 여러 회원의 프로필을 한 번에 (프로필 PK = userId). 프로필이 없는 회원은 map에 없다 */
    public java.util.Map<Long, UserProfile> findProfiles(java.util.Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return java.util.Map.of();
        }
        return userProfileRepository.findAllById(userIds).stream()
                .collect(java.util.stream.Collectors.toMap(UserProfile::getId, profile -> profile));
    }

    public ProfileResponse getProfile(Long userId) {
        return ProfileResponse.from(userProfileRepository.findById(userId).orElse(null));
    }

    /**
     * 프로필 저장 후 UserProfileChangedEvent를 발행한다. 리스너(visa 모듈)가 같은 트랜잭션에서
     * 등록된 비자의 서류 목록·관할 공관을 갱신하므로, 리스너가 실패하면 프로필 저장도 롤백된다.
     */
    @Transactional
    public ProfileResponse updateProfile(Long userId, ProfileUpdateRequest request) {
        if (request.birthDate() != null && request.birthDate().isAfter(LocalDate.now(clock))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "생년월일은 미래일 수 없습니다.");
        }
        UserProfile profile = userProfileRepository.findById(userId)
                .orElseGet(() -> userProfileRepository.save(UserProfile.create(getUserEntity(userId))));
        profile.update(request.birthDate(), request.residenceRegion(), request.militaryStatus());
        eventPublisher.publishEvent(new UserProfileChangedEvent(userId));
        return ProfileResponse.from(profile);
    }

    /** 관리자 권한 부여. 이미 발급된 access token에는 만료(최대 15분) 전까지 반영되지 않는다 */
    @Transactional
    public void grantAdmin(Long userId) {
        getUserEntity(userId).grantAdmin();
    }

    /** 관리자 대시보드: COUNT 쿼리 3번. today는 Asia/Seoul 날짜, created_at은 서버 시간(Asia/Seoul) 기준 */
    public UserStatsResponse getStats(LocalDate today) {
        return new UserStatsResponse(
                userRepository.countByWithdrawnAtIsNull(),
                userRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        today.atStartOfDay(), today.plusDays(1).atStartOfDay()),
                userRepository.countByWithdrawnAtIsNotNull());
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
