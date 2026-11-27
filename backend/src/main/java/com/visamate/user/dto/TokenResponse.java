package com.visamate.user.dto;

/**
 * @param refreshToken 앱(X-Client-Type: mobile)에만 채워진다. 웹은 httpOnly 쿠키로 받으므로 null.
 */
public record TokenResponse(
		String accessToken,
		String tokenType,
		long expiresIn,
		String refreshToken,
		UserResponse user
) {
}
