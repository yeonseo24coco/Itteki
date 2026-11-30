package com.itteki.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @param refreshToken 앱(X-Client-Type: mobile)에만 채워진다. 웹은 httpOnly 쿠키로 받으므로 null.
 */
public record TokenResponse(
		String accessToken,
		@Schema(allowableValues = "Bearer") String tokenType,
		@Schema(description = "액세스 토큰 유효기간(초)") long expiresIn,
		@Schema(types = {"string", "null"}, description = "앱에서만 채워짐. 웹은 httpOnly 쿠키") String refreshToken,
		UserResponse user
) {
}
