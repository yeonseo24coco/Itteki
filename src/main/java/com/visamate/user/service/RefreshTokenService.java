package com.visamate.user.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.global.security.SecurityProperties;
import com.visamate.user.entity.RefreshToken;
import com.visamate.user.entity.User;
import com.visamate.user.repository.RefreshTokenRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Refresh token 발급·회전·폐기. 원문은 32바이트 SecureRandom(Base64URL), DB에는 SHA-256 해시만 저장한다.
 */
@Slf4j
@Service
@Transactional
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;
    private final Duration ttl;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, Clock clock, SecurityProperties properties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
        this.ttl = properties.jwt().refreshTokenTtl();
    }

    /** 새 로그인: 새 family로 발급하고 원문을 돌려준다 */
    public String issueNewFamily(User user) {
        return issue(user, UUID.randomUUID().toString());
    }

    /**
     * 회전: 유효한 토큰이면 revoke 후 같은 family로 새 토큰을 발급한다.
     * 이미 revoke된 토큰의 재사용이면 탈취로 보고 family 전체를 revoke한다 (이 변경은 커밋되어야 하므로 예외 시 롤백하지 않음).
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public Rotated rotate(String rawToken) {
        RefreshToken current = refreshTokenRepository.findForUpdate(hash(rawToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        LocalDateTime now = now();
        if (current.isRevoked()) {
            int revoked = refreshTokenRepository.revokeFamily(current.getFamilyId(), now);
            log.warn("Refresh token reuse detected: userId={}, family revoked ({} active tokens)",
                    current.getUser().getId(), revoked);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        User user = current.getUser();
        if (current.isExpired(now) || user.isWithdrawn()) {
            current.revoke(now);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        current.revoke(now);
        return new Rotated(user, issue(user, current.getFamilyId()));
    }

    /** 로그아웃: 그 기기(family)의 토큰을 모두 revoke. 모르는 토큰이면 조용히 무시 */
    public void revokeFamilyOf(String rawToken) {
        refreshTokenRepository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), now()));
    }

    /** 비밀번호 변경·탈퇴: 그 사용자의 모든 기기 로그아웃 */
    public void revokeAll(Long userId) {
        refreshTokenRepository.revokeAllByUserId(userId, now());
    }

    /** 매일 04:10 만료된 토큰 삭제 */
    @Scheduled(cron = "0 10 4 * * *", zone = "Asia/Seoul")
    public void deleteExpired() {
        int deleted = refreshTokenRepository.deleteExpired(now());
        if (deleted > 0) {
            log.info("Deleted {} expired refresh tokens", deleted);
        }
    }

    private String issue(User user, String familyId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokenRepository.save(RefreshToken.create(user, hash(raw), familyId, now().plus(ttl)));
        return raw;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record Rotated(User user, String refreshToken) {
    }
}
