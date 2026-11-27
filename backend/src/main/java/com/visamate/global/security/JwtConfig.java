package com.visamate.global.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import org.springframework.core.env.Environment;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

	public static final String ROLE_CLAIM = "role";

	/** 저장소에 공개된 개발·테스트용 키의 접두사. 이 키들은 local/test 프로필에서만 허용한다. */
	static final List<String> PUBLIC_DEV_SECRET_PREFIXES = List.of("local-dev-only-", "test-only-");
	private static final Set<String> DEV_PROFILES = Set.of("local", "test");

	@Bean
	public SecretKey jwtSecretKey(JwtProperties props, Environment env) {
		return buildSecretKey(props.secret(), env.getActiveProfiles());
	}

	/**
	 * 운영에서 프로필 지정(SPRING_PROFILES_ACTIVE=prod)을 빠뜨려도 저장소에 공개된 개발용 키로 서버가 뜨면,
	 * 누구나 그 키로 토큰을 위조할 수 있다. 그래서 개발용 키는 local/test 프로필이 "명시적으로" 활성일 때만 허용하고,
	 * 그 외(프로필 없음, prod, local+prod 혼합 등)에는 기동을 막는다.
	 */
	static SecretKey buildSecretKey(String secret, String[] activeProfiles) {
		byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < 32) {
			throw new IllegalStateException("JWT_SECRET은 32바이트 이상이어야 합니다.");
		}
		boolean publicDevSecret = PUBLIC_DEV_SECRET_PREFIXES.stream().anyMatch(secret::startsWith);
		if (publicDevSecret) {
			boolean explicitlyDev = activeProfiles.length > 0
					&& Arrays.stream(activeProfiles).allMatch(DEV_PROFILES::contains);
			if (!explicitlyDev) {
				throw new IllegalStateException(
						"공개된 개발용 JWT 키는 local/test 프로필을 명시했을 때만 쓸 수 있습니다. "
								+ "운영에서는 SPRING_PROFILES_ACTIVE=prod 와 JWT_SECRET 을 설정하세요. (현재 활성 프로필: "
								+ Arrays.toString(activeProfiles) + ")");
			}
		}
		return new SecretKeySpec(bytes, "HmacSHA256");
	}

	@Bean
	public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
	}

	@Bean
	public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, JwtProperties props) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
				.macAlgorithm(MacAlgorithm.HS256)
				.build();
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				new JwtTimestampValidator(),
				new JwtIssuerValidator(props.issuer())));
		return decoder;
	}

	/** "role" 클레임(USER, ADMIN)을 ROLE_USER, ROLE_ADMIN 권한으로 바꾼다. */
	@Bean
	public JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName(ROLE_CLAIM);
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(authorities);
		return converter;
	}
}
