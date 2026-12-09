package com.visamate.global.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * visamate.security.* 설정 (application*.yml).
 *
 * @param allowedOrigins CORS·Origin 검사에서 허용할 출처. 비우면 같은 출처만 허용. 와일드카드 금지.
 * @param hsts           Strict-Transport-Security 헤더 사용 여부 (prod만 true)
 */
@ConfigurationProperties(prefix = "visamate.security")
public record SecurityProperties(List<String> allowedOrigins, boolean hsts, Jwt jwt, RefreshCookie refreshCookie) {

    public SecurityProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins.stream()
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .map(o -> o.endsWith("/") ? o.substring(0, o.length() - 1) : o)
                .map(o -> o.toLowerCase(Locale.ROOT))
                .toList();
        if (allowedOrigins.stream().anyMatch(o -> o.contains("*") || o.equals("null"))) {
            throw new IllegalStateException("visamate.security.allowed-origins 에는 와일드카드(*)·null을 쓸 수 없습니다.");
        }
        if (jwt == null) {
            throw new IllegalStateException("visamate.security.jwt 설정이 필요합니다.");
        }
        if (refreshCookie == null) {
            refreshCookie = new RefreshCookie(true);
        }
    }

    /**
     * @param secret          Base64 인코딩된 HS256 키 (32바이트 이상). 환경변수 JWT_SECRET
     * @param issuer          iss 클레임 (발급·검증 모두 사용)
     * @param accessTokenTtl  access token 유효기간 (15분)
     * @param refreshTokenTtl refresh token 유효기간 (14일, 사용할 때마다 새로 발급)
     */
    public record Jwt(String secret, String issuer, Duration accessTokenTtl, Duration refreshTokenTtl) {
        public Jwt {
            if (issuer == null || issuer.isBlank()) issuer = "visamate";
            if (accessTokenTtl == null) accessTokenTtl = Duration.ofMinutes(15);
            if (refreshTokenTtl == null) refreshTokenTtl = Duration.ofDays(14);
        }
    }

    /** @param secure 쿠키 Secure 속성. https 운영은 true, http://localhost 개발만 false */
    public record RefreshCookie(boolean secure) {
    }
}
