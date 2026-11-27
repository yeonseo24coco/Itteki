package com.visamate.global.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtSecretGuardTest {

	private static final String DEV_SECRET = "local-dev-only-secret-change-me-0123456789";
	private static final String TEST_SECRET = "test-only-secret-0123456789-abcdefghijklmnop";
	private static final String REAL_SECRET = "Zq8vN3x...this-would-come-from-JWT_SECRET-env-9f2c";

	private static String[] profiles(String... p) {
		return p;
	}

	@Test
	void devSecretIsAllowedWhenLocalOrTestIsExplicitlyActive() {
		assertThat(JwtConfig.buildSecretKey(DEV_SECRET, profiles("local"))).isNotNull();
		assertThat(JwtConfig.buildSecretKey(TEST_SECRET, profiles("test"))).isNotNull();
	}

	@Test
	void devSecretIsRejectedWithoutProfile() {
		// 운영에서 SPRING_PROFILES_ACTIVE를 빠뜨린 상황
		assertThatThrownBy(() -> JwtConfig.buildSecretKey(DEV_SECRET, profiles()))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("개발용 JWT 키");
	}

	@Test
	void devSecretIsRejectedInProdEvenMixedWithLocal() {
		assertThatThrownBy(() -> JwtConfig.buildSecretKey(DEV_SECRET, profiles("prod")))
				.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> JwtConfig.buildSecretKey(DEV_SECRET, profiles("local", "prod")))
				.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void realSecretWorksInAnyProfile() {
		assertThat(JwtConfig.buildSecretKey(REAL_SECRET, profiles("prod"))).isNotNull();
		assertThat(JwtConfig.buildSecretKey(REAL_SECRET, profiles())).isNotNull();
	}

	@Test
	void shortOrMissingSecretIsRejected() {
		assertThatThrownBy(() -> JwtConfig.buildSecretKey("too-short", profiles("prod")))
				.hasMessageContaining("32바이트");
		assertThatThrownBy(() -> JwtConfig.buildSecretKey(null, profiles("prod")))
				.hasMessageContaining("32바이트");
	}
}
