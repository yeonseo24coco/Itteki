package com.visamate.global.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * exp·nbf·iat 검증. 기본 JwtTimestampValidator 대신 쓰는 이유: 만료만 별도 오류 코드(token_expired)로 구분해
 * 401 응답의 error.code를 TOKEN_EXPIRED로 내려주기 위해서다 (프런트는 이 코드일 때만 refresh를 시도).
 * 서버 간 시계 오차를 위해 30초를 허용한다.
 */
public class AccessTokenTimestampValidator implements OAuth2TokenValidator<Jwt> {

    public static final String TOKEN_EXPIRED = "token_expired";
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(30);

    private final Clock clock;

    public AccessTokenTimestampValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Instant now = clock.instant();
        Instant expiresAt = jwt.getExpiresAt();
        if (expiresAt == null || jwt.getIssuedAt() == null) {
            return invalid("exp·iat 클레임이 필요합니다.");
        }
        if (now.minus(CLOCK_SKEW).isAfter(expiresAt)) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error(TOKEN_EXPIRED, "Access token expired", null));
        }
        if (jwt.getNotBefore() != null && now.plus(CLOCK_SKEW).isBefore(jwt.getNotBefore())) {
            return invalid("아직 사용할 수 없는 토큰입니다.");
        }
        if (now.plus(CLOCK_SKEW).isBefore(jwt.getIssuedAt())) {
            return invalid("발급 시각이 미래인 토큰입니다.");
        }
        return OAuth2TokenValidatorResult.success();
    }

    private static OAuth2TokenValidatorResult invalid(String description) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, description, null));
    }
}
