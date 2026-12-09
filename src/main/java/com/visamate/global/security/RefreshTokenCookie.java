package com.visamate.global.security;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * refresh_token 쿠키: HttpOnly(JS 접근 불가), SameSite=Strict(교차 사이트 요청에 실리지 않음),
 * Path=/api/auth(refresh·logout에만 전송), Max-Age=14일, Secure=설정값(prod true).
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "refresh_token";
    private static final String PATH = "/api/auth";

    private final boolean secure;
    private final Duration maxAge;

    public RefreshTokenCookie(SecurityProperties properties) {
        this.secure = properties.refreshCookie().secure();
        this.maxAge = properties.jwt().refreshTokenTtl();
    }

    public String issue(String rawToken) {
        return build(rawToken, maxAge).toString();
    }

    public String clear() {
        return build("", Duration.ZERO).toString();
    }

    private ResponseCookie build(String value, Duration age) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(age)
                .build();
    }
}
