package com.visamate.global.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;

/**
 * Access token 서명·검증 (Spring Security OAuth2 Resource Server의 Nimbus 구현, HS256).
 * - 키는 환경변수 JWT_SECRET(Base64, 32바이트 이상). 서명 키 실값은 저장소 어디에도 두지 않는다.
 * - local 프로필에서 JWT_SECRET이 비어 있으면 기동 시 SecureRandom 임시 키(48바이트)를 만든다
 *   (재시작하면 발급된 토큰이 모두 무효 → 로그인 풀림). 키 값은 로그에 남기지 않는다.
 * - local 이외 프로필은 키가 없거나 형식이 틀리거나 짧으면 기동을 실패시킨다 (임시 키 생성 금지).
 * - 인코더·디코더는 이 빈 하나의 키를 공유한다. 디코더는 HS256만 받아들이고(alg=none·RS256 등 거부),
 *   exp/nbf/iat·iss·sub를 검증한다.
 */
@Slf4j
@Configuration
public class JwtConfig {

    private static final int MIN_KEY_BYTES = 32;
    private static final int TEMP_KEY_BYTES = 48;

    @Bean
    public SecretKey jwtSigningKey(SecurityProperties properties, Environment environment) {
        String secret = properties.jwt().secret();
        if (secret == null || secret.isBlank()) {
            if (!environment.acceptsProfiles(Profiles.of("local"))) {
                throw new IllegalStateException("JWT_SECRET 환경변수가 없습니다. Base64 인코딩된 32바이트 이상 랜덤 키를 설정하세요.");
            }
            byte[] temp = new byte[TEMP_KEY_BYTES];
            new SecureRandom().nextBytes(temp);
            log.warn("임시 JWT 키 사용 — 재시작하면 모든 로그인이 풀립니다. 고정하려면 JWT_SECRET 설정");
            return new SecretKeySpec(temp, "HmacSHA256");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_SECRET은 Base64 인코딩 값이어야 합니다.");
        }
        if (key.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET은 디코딩 후 32바이트(256bit) 이상이어야 합니다.");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey, SecurityProperties properties, Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new AccessTokenTimestampValidator(clock),
                new JwtIssuerValidator(properties.jwt().issuer()),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && sub.matches("\\d+"))));
        return decoder;
    }
}
