package com.visamate.user.service;

import com.visamate.global.security.JwtConfig;
import com.visamate.global.security.JwtProperties;
import com.visamate.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/** 액세스 토큰(JWT, HS256) 발급. sub = 회원 id, role = USER/ADMIN. */
@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

	private final JwtEncoder jwtEncoder;
	private final JwtProperties props;
	private final Clock clock;

	public String issue(User user) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(props.issuer())
				.subject(String.valueOf(user.getId()))
				.issuedAt(now)
				.expiresAt(now.plus(props.accessTokenTtl()))
				.claim(JwtConfig.ROLE_CLAIM, user.getRole().name())
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	public long ttlSeconds() {
		return props.accessTokenTtl().toSeconds();
	}
}
