package com.visamate.user.controller;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.response.ApiResponse;
import com.visamate.global.security.RefreshTokenCookie;
import com.visamate.user.dto.LoginRequest;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.dto.TokenResponse;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.service.AuthService;
import com.visamate.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 인증 API. access token은 응답 바디, refresh token은 HttpOnly 쿠키(refresh_token, Path=/api/auth).
 * login·refresh·logout은 OriginCheckFilter가 Origin 헤더를 검사한다.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthApiController {

    private final UserService userService;
    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ApiResponse.ok(userService.signup(request));
    }

    /** JSON { email, password } → { accessToken, expiresIn, user } + refresh 쿠키. 실패 401 LOGIN_FAILED */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthService.AuthResult result = authService.login(request);
        return withRefreshCookie(result);
    }

    /** 쿠키의 refresh token을 회전하고 새 access token을 준다. 실패하면 401 + 쿠키 삭제 */
    @PostMapping("/refresh")
    public ResponseEntity<? extends ApiResponse<?>> refresh(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        try {
            return withRefreshCookie(authService.refresh(refreshToken));
        } catch (BusinessException e) {
            return ResponseEntity.status(e.getErrorCode().getStatus())
                    .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear())
                    .body(ApiResponse.fail(e.getErrorCode().name(), e.getErrorCode().getMessage()));
        }
    }

    /** 이 기기의 refresh token(family)을 폐기하고 쿠키를 지운다. access token은 만료(최대 15분)까지 유효 */
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear())
                .body(ApiResponse.ok());
    }

    private ResponseEntity<ApiResponse<TokenResponse>> withRefreshCookie(AuthService.AuthResult result) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.issue(result.refreshToken()))
                .body(ApiResponse.ok(result.body()));
    }
}
