package com.visamate.global.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param secret            HS256 서명 키. 32바이트(256비트) 이상이어야 한다. 환경변수 JWT_SECRET으로만 주입.
 * @param issuer            토큰 발급자(iss)
 * @param accessTokenTtl    액세스 토큰 유효기간
 * @param refreshTokenTtl   리프레시 토큰 유효기간
 * @param cookieSecure      리프레시 쿠키 Secure 속성 (운영 true, 로컬 http 개발 false)
 */
@ConfigurationProperties(prefix = "visamate.jwt")
public record JwtProperties(
		String secret,
		String issuer,
		Duration accessTokenTtl,
		Duration refreshTokenTtl,
		boolean cookieSecure
) {
}
