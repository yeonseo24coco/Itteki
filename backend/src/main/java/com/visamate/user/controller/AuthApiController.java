package com.visamate.user.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.global.security.JwtProperties;
import com.visamate.user.dto.AuthRequests.LoginRequest;
import com.visamate.user.dto.AuthRequests.RefreshRequest;
import com.visamate.user.dto.AuthRequests.SignupRequest;
import com.visamate.user.dto.TokenResponse;
import com.visamate.user.service.AuthService;
import com.visamate.user.service.AuthService.AuthResult;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * 토큰 전달 방식
 * - 웹: 리프레시 토큰을 httpOnly 쿠키(Path=/api/v1/auth)로만 주고받는다. JS에서 읽을 수 없다.
 * - 앱: 요청 헤더 X-Client-Type: mobile 이면 리프레시 토큰을 응답 본문에 담고, 재발급 때도 본문으로 받는다.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthApiController {

	public static final String CLIENT_TYPE_HEADER = "X-Client-Type";
	public static final String REFRESH_COOKIE = "refresh_token";
	private static final String COOKIE_PATH = "/api/v1/auth";

	private final AuthService authService;
	private final JwtProperties jwtProperties;

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<TokenResponse> signup(@Valid @RequestBody SignupRequest req,
			@RequestHeader(value = CLIENT_TYPE_HEADER, required = false) String clientType,
			HttpServletResponse res) {
		return ApiResponse.ok(deliver(authService.signup(req), clientType, res));
	}

	@PostMapping("/login")
	public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest req,
			@RequestHeader(value = CLIENT_TYPE_HEADER, required = false) String clientType,
			HttpServletResponse res) {
		return ApiResponse.ok(deliver(authService.login(req), clientType, res));
	}

	@PostMapping("/refresh")
	public ApiResponse<TokenResponse> refresh(@RequestBody(required = false) RefreshRequest body,
			@CookieValue(value = REFRESH_COOKIE, required = false) String cookieToken,
			@RequestHeader(value = CLIENT_TYPE_HEADER, required = false) String clientType,
			HttpServletResponse res) {
		return ApiResponse.ok(deliver(authService.refresh(pick(body, cookieToken)), clientType, res));
	}

	@PostMapping("/logout")
	public ApiResponse<Void> logout(@RequestBody(required = false) RefreshRequest body,
			@CookieValue(value = REFRESH_COOKIE, required = false) String cookieToken,
			HttpServletResponse res) {
		authService.logout(pick(body, cookieToken));
		res.addHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString());
		return ApiResponse.ok();
	}

	private TokenResponse deliver(AuthResult result, String clientType, HttpServletResponse res) {
		boolean mobile = "mobile".equalsIgnoreCase(clientType);
		if (!mobile) {
			res.addHeader(HttpHeaders.SET_COOKIE,
					refreshCookie(result.refreshToken(), result.refreshTokenTtl()).toString());
		}
		return new TokenResponse(
				result.accessToken(),
				"Bearer",
				result.accessTokenExpiresIn(),
				mobile ? result.refreshToken() : null,
				result.user());
	}

	private ResponseCookie refreshCookie(String value, Duration maxAge) {
		return ResponseCookie.from(REFRESH_COOKIE, value)
				.httpOnly(true)
				.secure(jwtProperties.cookieSecure())
				.sameSite("Strict")
				.path(COOKIE_PATH)
				.maxAge(maxAge)
				.build();
	}

	private static String pick(RefreshRequest body, String cookieToken) {
		if (body != null && body.refreshToken() != null && !body.refreshToken().isBlank()) {
			return body.refreshToken();
		}
		return cookieToken;
	}
}
