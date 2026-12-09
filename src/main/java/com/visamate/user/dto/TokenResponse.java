package com.visamate.user.dto;

/**
 * 로그인·refresh·비밀번호 변경 응답. access token은 응답 바디로만 내려가고 프런트는 메모리에만 보관한다.
 * refresh token은 바디에 싣지 않고 HttpOnly 쿠키(refresh_token)로만 내려간다.
 *
 * @param expiresIn access token 유효기간(초)
 */
public record TokenResponse(String accessToken, long expiresIn, UserResponse user) {

    @Override
    public String toString() {
        return "TokenResponse[accessToken=****, expiresIn=" + expiresIn + ", user=" + user + "]";
    }
}
