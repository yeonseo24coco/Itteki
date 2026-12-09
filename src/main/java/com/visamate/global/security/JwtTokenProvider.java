package com.visamate.global.security;

import com.visamate.user.entity.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Access token(JWT, HS256) 발급. claims = iss, sub(userId), email, nickname, role, iat, exp, jti.
 */
@Component
public class JwtTokenProvider {

    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_NICKNAME = "nickname";
    public static final String CLAIM_ROLE = "role";

    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final String issuer;
    private final Duration accessTokenTtl;

    public JwtTokenProvider(JwtEncoder jwtEncoder, Clock clock, SecurityProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.issuer = properties.jwt().issuer();
        this.accessTokenTtl = properties.jwt().accessTokenTtl();
    }

    public AccessToken issue(User user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(accessTokenTtl))
                .id(UUID.randomUUID().toString())
                .claim(CLAIM_EMAIL, user.getEmail())
                .claim(CLAIM_NICKNAME, user.getNickname())
                .claim(CLAIM_ROLE, user.getRole().name())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, accessTokenTtl.toSeconds());
    }

    /** @param expiresIn 초 단위 유효기간 */
    public record AccessToken(String value, long expiresIn) {
    }
}
