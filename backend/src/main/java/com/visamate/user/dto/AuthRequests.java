package com.visamate.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthRequests {

	private AuthRequests() {
	}

	public record SignupRequest(
			@NotBlank @Email @Size(max = 255) String email,
			@NotBlank @Size(min = 8, max = 64) String password,
			@NotBlank @Size(max = 20) String nickname
	) {
	}

	public record LoginRequest(
			@NotBlank @Email String email,
			@NotBlank String password
	) {
	}

	/** 앱은 본문으로, 웹은 httpOnly 쿠키로 리프레시 토큰을 보낸다. 둘 다 없으면 401. */
	public record RefreshRequest(String refreshToken) {
	}
}
