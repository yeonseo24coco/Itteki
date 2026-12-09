package com.visamate.user.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.global.security.JwtTokenProvider;
import com.visamate.user.dto.LoginRequest;
import com.visamate.user.dto.PasswordChangeRequest;
import com.visamate.user.dto.TokenResponse;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.dto.WithdrawRequest;
import com.visamate.user.entity.User;
import com.visamate.user.repository.UserProfileRepository;
import com.visamate.user.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * 로그인·토큰 재발급·로그아웃·비밀번호 변경·탈퇴.
 * 응답(TokenResponse)과 쿠키에 실을 refresh token 원문을 함께 돌려주고, 쿠키 설정은 컨트롤러가 한다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** 없는 이메일에도 비밀번호 해시 비교를 한 번 수행해 응답 시간으로 가입 여부가 드러나지 않게 한다 */
    private String dummyPasswordHash;

    @PostConstruct
    void initDummyHash() {
        dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /** 실패 사유(없는 계정·틀린 비밀번호·탈퇴 계정)는 모두 LOGIN_FAILED 하나로 응답한다 */
    public AuthResult login(LoginRequest request) {
        Optional<User> found = userRepository.findByEmail(UserService.normalizeEmail(request.email()));
        String hash = found.map(User::getPassword).orElse(dummyPasswordHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !matches || found.get().isWithdrawn()) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        User user = found.get();
        return issue(user, refreshTokenService.issueNewFamily(user));
    }

    /** refresh token 회전 + 새 access token. 실패하면 BusinessException(UNAUTHORIZED) */
    @Transactional(noRollbackFor = BusinessException.class)
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        RefreshTokenService.Rotated rotated = refreshTokenService.rotate(rawRefreshToken);
        return issue(rotated.user(), rotated.refreshToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revokeFamilyOf(rawRefreshToken);
        }
    }

    /**
     * 비밀번호 변경. 그 사용자의 refresh token을 모두 revoke(다른 기기 로그아웃)하고, 이 기기용 새 토큰을 발급한다.
     * (다른 기기의 access token은 만료(최대 15분)까지 유효하다)
     */
    public AuthResult changePassword(Long userId, PasswordChangeRequest request) {
        User user = activeUser(userId);
        verifyPassword(user, request.currentPassword());
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "새 비밀번호가 현재 비밀번호와 같습니다.");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenService.revokeAll(userId);
        return issue(user, refreshTokenService.issueNewFamily(user));
    }

    /**
     * 회원 탈퇴 (소프트 삭제 + 익명화). 비자·할 일·알림·커뮤니티 글 등 다른 모듈이 users를 FK로 참조하므로
     * 행을 지우지 않고 이메일·닉네임·비밀번호·프로필을 지운 뒤 UserWithdrawnEvent를 발행한다.
     */
    public void withdraw(Long userId, WithdrawRequest request) {
        User user = activeUser(userId);
        verifyPassword(user, request.password());
        refreshTokenService.revokeAll(userId);
        // revokeAll이 영속성 컨텍스트를 비우므로 다시 읽는다
        user = activeUser(userId);
        user.withdraw(passwordEncoder.encode(UUID.randomUUID().toString()), LocalDateTime.now(clock));
        userProfileRepository.findById(userId).ifPresent(profile -> profile.update(null, null, null));
        eventPublisher.publishEvent(new UserWithdrawnEvent(userId));
    }

    private User activeUser(Long userId) {
        return userRepository.findById(userId)
                .filter(u -> !u.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    private void verifyPassword(User user, String rawPassword) {
        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_PASSWORD);
        }
    }

    private AuthResult issue(User user, String refreshToken) {
        JwtTokenProvider.AccessToken access = jwtTokenProvider.issue(user);
        return new AuthResult(new TokenResponse(access.value(), access.expiresIn(), UserResponse.from(user)), refreshToken);
    }

    /** @param refreshToken 쿠키로만 내려보낼 refresh token 원문 */
    public record AuthResult(TokenResponse body, String refreshToken) {
        @Override
        public String toString() {
            return "AuthResult[" + body + ", refreshToken=****]";
        }
    }
}
