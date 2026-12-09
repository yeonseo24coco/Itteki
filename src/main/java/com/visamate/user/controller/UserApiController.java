package com.visamate.user.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.global.security.RefreshTokenCookie;
import com.visamate.user.dto.PasswordChangeRequest;
import com.visamate.user.dto.TokenResponse;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.dto.WithdrawRequest;
import com.visamate.user.service.AuthService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserApiController {

    private final UserService userService;
    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    /** 내 정보. access token이 없거나 유효하지 않으면 401 */
    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(userService.getUser(loginUser.getId()));
    }

    /**
     * 비밀번호 변경. 현재 비밀번호가 틀리면 400 INVALID_PASSWORD.
     * 다른 기기의 refresh token은 모두 폐기되고, 이 기기용 새 토큰(바디 + 쿠키)을 준다.
     */
    @PutMapping("/me/password")
    public ResponseEntity<ApiResponse<TokenResponse>> changePassword(@AuthenticationPrincipal LoginUser loginUser,
                                                                     @Valid @RequestBody PasswordChangeRequest request) {
        AuthService.AuthResult result = authService.changePassword(loginUser.getId(), request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.issue(result.refreshToken()))
                .body(ApiResponse.ok(result.body()));
    }

    /** 회원 탈퇴. 비밀번호 확인 후 개인정보 익명화 + 모든 refresh token 폐기 + 쿠키 삭제 */
    @DeleteMapping("/me")
    public ResponseEntity<ApiResponse<Void>> withdraw(@AuthenticationPrincipal LoginUser loginUser,
                                                      @Valid @RequestBody WithdrawRequest request) {
        authService.withdraw(loginUser.getId(), request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear())
                .body(ApiResponse.ok());
    }
}
