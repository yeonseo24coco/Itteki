package com.visamate.user.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.visamate.user.entity.RefreshToken;
import com.visamate.user.entity.UserProfile;
import com.visamate.user.repository.RefreshTokenRepository;
import com.visamate.user.repository.UserProfileRepository;
import com.visamate.user.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthApiControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired UserProfileRepository userProfileRepository;
    @Autowired RefreshTokenRepository refreshTokenRepository;
    @Autowired JwtEncoder jwtEncoder;

    private static final String EMAIL = "tester@example.com";
    private static final String PASSWORD = "password123";
    private static final String SIGNUP_JSON = """
            {"email": " Tester@Example.com ", "password": "password123", "nickname": "워홀러"}
            """;

    // ---------------------------------------------------------------- 가입·로그인

    @Test
    @DisplayName("회원가입 → JSON 로그인(access 바디 + refresh HttpOnly 쿠키) → Bearer로 /me")
    void signupLoginMe() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.password").doesNotExist());

        var user = userRepository.findByEmail(EMAIL).orElseThrow();
        assertThat(user.getPassword()).isNotEqualTo(PASSWORD).startsWith("{bcrypt}");
        assertThat(userProfileRepository.findById(user.getId())).get()
                .extracting(UserProfile::getMilitaryStatus).isNull();

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"TESTER@example.com\", \"password\": \"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.user.nickname").value("워홀러"))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().path("refresh_token", "/api/auth"))
                .andExpect(cookie().maxAge("refresh_token", 14 * 24 * 3600))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
                .andReturn();

        // 세션을 만들지 않는다 (무상태)
        assertThat(login.getRequest().getSession(false)).isNull();
        assertThat(login.getResponse().getCookie("JSESSIONID")).isNull();

        // DB에는 원문이 아니라 SHA-256 해시만 저장된다
        String raw = login.getResponse().getCookie("refresh_token").getValue();
        List<RefreshToken> stored = refreshTokenRepository.findAll();
        assertThat(stored).hasSize(1);
        assertThat(stored.get(0).getTokenHash()).hasSize(64).isNotEqualTo(raw);

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(user.getId()))
                .andExpect(jsonPath("$.data.email").value(EMAIL));
    }

    @Test
    @DisplayName("같은 이메일(대소문자 무시)로 다시 가입하면 409")
    void duplicateEmail() throws Exception {
        signup();
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@EXAMPLE.com", "password": "password123", "nickname": "다른사람"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    @DisplayName("입력값 검증 실패는 400과 메시지")
    void validation() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "not-an-email", "password": "onlyletters", "nickname": "a"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.message").isNotEmpty());
    }

    @Test
    @DisplayName("비밀번호가 틀리거나 없는 계정이면 같은 401 LOGIN_FAILED (계정 존재 여부 노출 없음), 쿠키 없음")
    void loginFailed() throws Exception {
        signup();
        MvcResult wrongPassword = mockMvc.perform(loginRequest(EMAIL, "wrong-password1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("LOGIN_FAILED"))
                .andExpect(cookie().doesNotExist("refresh_token"))
                .andReturn();
        MvcResult noAccount = mockMvc.perform(loginRequest("nobody@example.com", "wrong-password1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("LOGIN_FAILED"))
                .andReturn();
        assertThat(noAccount.getResponse().getContentAsString())
                .isEqualTo(wrongPassword.getResponse().getContentAsString());
    }

    // ---------------------------------------------------------------- access token

    @Test
    @DisplayName("토큰 없이 보호된 API → 401 UNAUTHORIZED JSON")
    void unauthorized() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("만료된 access token → 401 TOKEN_EXPIRED")
    void expiredAccessToken() throws Exception {
        Long userId = signup();
        Instant past = Instant.now().minus(1, ChronoUnit.HOURS);
        String expired = encode(jwtEncoder, userId, past.minus(15, ChronoUnit.MINUTES), past);

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("TOKEN_EXPIRED"))
                .andExpect(jsonPath("$.error.message").value("로그인이 만료되었습니다."));
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰·형식이 깨진 토큰·alg=none 토큰 → 401 UNAUTHORIZED")
    void invalidSignature() throws Exception {
        Long userId = signup();
        byte[] otherKey = "another-secret-key-that-is-32-bytes-or-more!!".getBytes();
        JwtEncoder forger = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(otherKey, "HmacSHA256")));
        Instant now = Instant.now();
        String forged = encode(forger, userId, now, now.plus(15, ChronoUnit.MINUTES));

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));

        // 서명 부분을 떼어낸 alg=none 토큰
        String header = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes());
        String payload = forged.split("\\.")[1];
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + header + "." + payload + "."))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("만료된 access token이 붙어 있어도 /api/auth/** (refresh)는 막히지 않는다")
    void staleBearerIgnoredOnAuthEndpoints() throws Exception {
        signup();
        MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();
        mockMvc.perform(post("/api/auth/refresh")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
                        .cookie(refreshCookie(login)))
                .andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- refresh 회전

    @Test
    @DisplayName("refresh: 새 access·새 쿠키 발급, 옛 토큰 재사용 시 family 전체 무효화")
    void refreshRotationAndReuseDetection() throws Exception {
        signup();
        MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andExpect(status().isOk()).andReturn();
        Cookie first = refreshCookie(login);

        MvcResult refreshed = mockMvc.perform(post("/api/auth/refresh").cookie(first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andReturn();
        Cookie second = refreshCookie(refreshed);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(refreshed)))
                .andExpect(status().isOk());

        // 이미 회전된(폐기된) 첫 토큰을 다시 쓰면 → 401 + 쿠키 삭제
        mockMvc.perform(post("/api/auth/refresh").cookie(first))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
                .andExpect(cookie().maxAge("refresh_token", 0));

        // 탈취로 보고 같은 family의 최신 토큰까지 무효화된다
        mockMvc.perform(post("/api/auth/refresh").cookie(second))
                .andExpect(status().isUnauthorized());
        assertThat(refreshTokenRepository.findAll()).allMatch(RefreshToken::isRevoked);
    }

    @Test
    @DisplayName("refresh 쿠키가 없거나 모르는 값이면 401")
    void refreshWithoutCookie() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", "unknown-token")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Origin이 허용 출처와 다르면 refresh·login·logout 403, 같은 출처면 통과")
    void originMismatch() throws Exception {
        signup();
        MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();

        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(login))
                        .header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(loginRequest(EMAIL, PASSWORD).header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.ORIGIN, "null"))
                .andExpect(status().isForbidden());

        // MockMvc 기본 요청 출처는 http://localhost
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(login))
                        .header(HttpHeaders.ORIGIN, "http://localhost"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("브라우저처럼 Origin을 붙인 요청: 개발 프런트(5173, Vite 프록시로 Host는 8080)는 login·refresh·logout 200, 다른 출처 403")
    void devFrontendOriginThroughViteProxy() throws Exception {
        signup();
        for (String devOrigin : List.of("http://localhost:5173", "http://127.0.0.1:5173")) {
            MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)
                            .header(HttpHeaders.HOST, "localhost:8080")
                            .header(HttpHeaders.ORIGIN, devOrigin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.accessToken").isString())
                    .andReturn();
            MvcResult refreshed = mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(login))
                            .header(HttpHeaders.HOST, "localhost:8080")
                            .header(HttpHeaders.ORIGIN, devOrigin))
                    .andExpect(status().isOk())
                    .andReturn();
            mockMvc.perform(post("/api/auth/logout").cookie(refreshCookie(refreshed))
                            .header(HttpHeaders.HOST, "localhost:8080")
                            .header(HttpHeaders.ORIGIN, devOrigin))
                    .andExpect(status().isOk());
        }

        MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();
        for (String badOrigin : List.of("http://localhost:5174", "https://localhost:5173", "http://evil.example:5173")) {
            mockMvc.perform(loginRequest(EMAIL, PASSWORD)
                            .header(HttpHeaders.HOST, "localhost:8080")
                            .header(HttpHeaders.ORIGIN, badOrigin))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(login))
                            .header(HttpHeaders.HOST, "localhost:8080")
                            .header(HttpHeaders.ORIGIN, badOrigin))
                    .andExpect(status().isForbidden());
        }
    }

    // ---------------------------------------------------------------- 로그아웃

    @Test
    @DisplayName("로그아웃 → 쿠키 삭제, 그 refresh token은 더 이상 쓸 수 없다")
    void logoutRevokesRefresh() throws Exception {
        signup();
        MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();
        Cookie refresh = refreshCookie(login);

        mockMvc.perform(post("/api/auth/logout").cookie(refresh))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("refresh_token", 0));

        mockMvc.perform(post("/api/auth/refresh").cookie(refresh))
                .andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- 비밀번호 변경

    @Test
    @DisplayName("비밀번호 변경 → 새 토큰 발급, 다른 기기 refresh 무효, 새 비밀번호로만 로그인")
    void changePassword() throws Exception {
        signup();
        MvcResult deviceA = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();
        MvcResult deviceB = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();

        MvcResult changed = mockMvc.perform(put("/api/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken(deviceA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"password123\", \"newPassword\": \"newPassword456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andReturn();

        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(deviceB)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(deviceA)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(changed)))
                .andExpect(status().isOk());

        mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(loginRequest(EMAIL, "newPassword456")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("현재 비밀번호가 틀리면 400 INVALID_PASSWORD, 새 비밀번호 규칙 위반은 400 INVALID_INPUT")
    void changePasswordRejected() throws Exception {
        signup();
        String access = accessToken(mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn());

        mockMvc.perform(put("/api/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"wrong-pass1\", \"newPassword\": \"newPassword456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PASSWORD"));

        mockMvc.perform(put("/api/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"password123\", \"newPassword\": \"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

        mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- 탈퇴

    @Test
    @DisplayName("탈퇴 → 개인정보 익명화, refresh 무효, 같은 이메일로 로그인 불가 (재가입은 가능)")
    void withdraw() throws Exception {
        Long userId = signup();
        MvcResult login = mockMvc.perform(loginRequest(EMAIL, PASSWORD)).andReturn();
        String access = accessToken(login);

        mockMvc.perform(delete("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\": \"wrong-pass1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PASSWORD"));

        mockMvc.perform(delete("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\": \"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("refresh_token", 0));

        var withdrawn = userRepository.findById(userId).orElseThrow();
        assertThat(withdrawn.isWithdrawn()).isTrue();
        assertThat(withdrawn.getEmail()).doesNotContain("tester");
        assertThat(withdrawn.getNickname()).isNotEqualTo("워홀러");

        mockMvc.perform(loginRequest(EMAIL, PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("LOGIN_FAILED"));
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie(login)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON))
                .andExpect(status().isCreated());
    }

    // ---------------------------------------------------------------- 보안 헤더

    @Test
    @DisplayName("보안 헤더: CSP·nosniff·Referrer-Policy·Permissions-Policy·X-Frame-Options, local은 HSTS 없음")
    void securityHeaders() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("Content-Security-Policy", containsString("https://cdn.jsdelivr.net")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy", containsString("microphone=()")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().doesNotExist("Strict-Transport-Security"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    // ---------------------------------------------------------------- helpers

    private Long signup() throws Exception {
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON))
                .andExpect(status().isCreated());
        return userRepository.findByEmail(EMAIL).orElseThrow().getId();
    }

    private MockHttpServletRequestBuilder loginRequest(String email, String password) throws Exception {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new java.util.LinkedHashMap<>(java.util.Map.of(
                        "email", email, "password", password))));
    }

    private String accessToken(MvcResult result) throws Exception {
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("accessToken").asText();
    }

    private static Cookie refreshCookie(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie("refresh_token");
        assertThat(cookie).isNotNull();
        return new Cookie(cookie.getName(), cookie.getValue());
    }

    private static String encode(JwtEncoder encoder, Long userId, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("visamate")
                .subject(String.valueOf(userId))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("email", EMAIL)
                .claim("nickname", "워홀러")
                .claim("role", "USER")
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
