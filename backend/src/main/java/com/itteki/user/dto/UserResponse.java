package com.itteki.user.dto;

import com.itteki.user.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;

public record UserResponse(
		Long id,
		String email,
		String nickname,
		@Schema(allowableValues = {"USER", "ADMIN"}) String role
) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole().name());
	}
}
