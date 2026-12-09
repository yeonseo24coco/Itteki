package com.visamate.global.security;

import com.visamate.user.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 이 파일의 키 문자열은 모두 테스트 전용 더미이며 실서비스 키가 아니다. */
class JwtConfigTest {

    private final JwtConfig config = new JwtConfig();

    @Test
    @DisplayName("local + JWT_SECRET 비어 있음 → 기동 시마다 다른 48바이트 임시 키 생성")
    void localWithoutSecretGeneratesTemporaryKey() {
        SecretKey first = config.jwtSigningKey(props(""), env("local"));
        SecretKey second = config.jwtSigningKey(props(null), env("local"));

        assertThat(first.getEncoded()).hasSize(48);
        assertThat(second.getEncoded()).hasSize(48).isNotEqualTo(first.getEncoded());
    }

    @Test
    @DisplayName("임시 키로 발급한 access token을 같은 키를 쓰는 디코더가 검증한다")
    void temporaryKeySignsAndVerifies() {
        SecurityProperties props = props("");
        SecretKey key = config.jwtSigningKey(props, env("local"));
        JwtEncoder encoder = config.jwtEncoder(key);
        JwtDecoder decoder = config.jwtDecoder(key, props, Clock.systemUTC());

        User user = User.create("dummy@example.com", "{noop}x", "더미");
        ReflectionTestUtils.setField(user, "id", 7L);
        String token = new JwtTokenProvider(encoder, Clock.systemUTC(), props).issue(user).value();

        assertThat(decoder.decode(token).getSubject()).isEqualTo("7");

        // 다른 임시 키(= 재시작 후)로 만든 디코더는 받아들이지 않는다
        JwtDecoder afterRestart = config.jwtDecoder(config.jwtSigningKey(props, env("local")), props, Clock.systemUTC());
        assertThatThrownBy(() -> afterRestart.decode(token)).isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("local 이외 프로필(prod 등)은 키가 없으면 임시 키를 만들지 않고 기동 실패")
    void nonLocalWithoutSecretFails() {
        assertThatThrownBy(() -> config.jwtSigningKey(props(""), env("prod"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> config.jwtSigningKey(props(null), env("prod"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> config.jwtSigningKey(props("  "), new MockEnvironment())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("키가 Base64가 아니거나 32바이트 미만이면 프로필과 상관없이 기동 실패")
    void invalidSecretFails() {
        for (String profile : List.of("local", "prod")) {
            assertThatThrownBy(() -> config.jwtSigningKey(props(b64("too-short")), env(profile)))
                    .isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> config.jwtSigningKey(props("not base64 !!"), env(profile)))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("충분히 긴 JWT_SECRET은 어느 프로필에서나 그대로 사용")
    void validSecretIsUsed() {
        byte[] raw = "dummy-test-only-key-not-a-real-service-key-48-bytes!".getBytes(StandardCharsets.UTF_8);
        String secret = Base64.getEncoder().encodeToString(raw);

        assertThat(config.jwtSigningKey(props(secret), env("prod")).getEncoded()).isEqualTo(raw);
        assertThat(config.jwtSigningKey(props(secret), env("local")).getEncoded()).isEqualTo(raw);
    }

    private static MockEnvironment env(String profile) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profile);
        return env;
    }

    private static SecurityProperties props(String secret) {
        return new SecurityProperties(List.of(), false,
                new SecurityProperties.Jwt(secret, null, null, null), null);
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
