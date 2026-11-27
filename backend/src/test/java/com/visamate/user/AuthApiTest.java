package com.visamate.user;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTest {

	private static final String PASSWORD = "password1234";

	@Autowired
	MockMvc mockMvc;

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

	private static String signupBody(String email, String password) {
		return """
				{"email":"%s","password":"%s","nickname":"워홀러"}""".formatted(email, password);
	}

	private static String loginBody(String email, String password) {
		return """
				{"email":"%s","password":"%s"}""".formatted(email, password);
	}

	private MvcResult signupWeb(String email) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(signupBody(email, PASSWORD)))
				.andExpect(status().isCreated())
				.andReturn();
	}

	private MvcResult loginMobile(String email) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login")
						.header("X-Client-Type", "mobile")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn();
	}

	private MvcResult refreshMobile(String refreshToken) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/refresh")
						.header("X-Client-Type", "mobile")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)))
				.andReturn();
	}

	private static String json(MvcResult r, String path) throws Exception {
		return JsonPath.read(r.getResponse().getContentAsString(), path);
	}

	@Test
	void webSignupSetsHttpOnlyCookieAndAccessTokenWorksForMe() throws Exception {
		String email = uniqueEmail();
		MvcResult r = signupWeb(email);

		assertThat(json(r, "$.data.tokenType")).isEqualTo("Bearer");
		assertThat((Object) JsonPath.read(r.getResponse().getContentAsString(), "$.data.refreshToken")).isNull();
		String setCookie = r.getResponse().getHeader("Set-Cookie");
		assertThat(setCookie).contains("refresh_token=", "HttpOnly", "Path=/api/v1/auth", "SameSite=Strict");

		mockMvc.perform(get("/api/v1/users/me")
						.header("Authorization", "Bearer " + json(r, "$.data.accessToken")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.email").value(email))
				.andExpect(jsonPath("$.data.nickname").value("워홀러"))
				.andExpect(jsonPath("$.data.role").value("USER"));
	}

	@Test
	void duplicateEmailIsRejectedIgnoringCase() throws Exception {
		String email = uniqueEmail();
		signupWeb(email);

		mockMvc.perform(post("/api/v1/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(signupBody(email.toUpperCase(), PASSWORD)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
	}

	@Test
	void wrongPasswordAndUnknownEmailGiveSameError() throws Exception {
		String email = uniqueEmail();
		signupWeb(email);

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(email, "wrong-password")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginBody(uniqueEmail(), PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void shortPasswordIsInvalidInput() throws Exception {
		mockMvc.perform(post("/api/v1/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content(signupBody(uniqueEmail(), "short")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
				.andExpect(jsonPath("$.error.message").value(containsString("password")));
	}

	@Test
	void mobileRefreshRotatesAndReuseRevokesWholeFamily() throws Exception {
		String email = uniqueEmail();
		signupWeb(email);

		MvcResult login = loginMobile(email);
		assertThat(login.getResponse().getHeader("Set-Cookie")).isNull();
		String first = json(login, "$.data.refreshToken");

		MvcResult rotated = refreshMobile(first);
		assertThat(rotated.getResponse().getStatus()).isEqualTo(200);
		String second = json(rotated, "$.data.refreshToken");
		assertThat(second).isNotEqualTo(first);

		// 이미 회전된 토큰 재사용 → 거부, 그리고 최신 토큰까지 폐기된다
		MvcResult reuse = refreshMobile(first);
		assertThat(reuse.getResponse().getStatus()).isEqualTo(401);
		assertThat(json(reuse, "$.error.code")).isEqualTo("INVALID_REFRESH_TOKEN");

		assertThat(refreshMobile(second).getResponse().getStatus()).isEqualTo(401);
	}

	@Test
	void webRefreshUsesCookieAndLogoutRevokesIt() throws Exception {
		MvcResult signup = signupWeb(uniqueEmail());
		Cookie cookie = signup.getResponse().getCookie("refresh_token");
		assertThat(cookie).isNotNull();

		MvcResult refreshed = mockMvc.perform(post("/api/v1/auth/refresh").cookie(cookie))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.data.refreshToken").value(nullValue()))
				.andReturn();
		Cookie rotated = refreshed.getResponse().getCookie("refresh_token");

		mockMvc.perform(post("/api/v1/auth/logout").cookie(rotated))
				.andExpect(status().isOk())
				.andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

		mockMvc.perform(post("/api/v1/auth/refresh").cookie(rotated))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}

	@Test
	void missingOrForgedAccessTokenIsJson401() throws Exception {
		mockMvc.perform(get("/api/v1/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));

		mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer not.a.jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
	}

	@Test
	void refreshWithoutTokenIs401() throws Exception {
		mockMvc.perform(post("/api/v1/auth/refresh"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
	}
}
