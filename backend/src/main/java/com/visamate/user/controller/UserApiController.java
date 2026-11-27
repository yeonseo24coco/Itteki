package com.visamate.user.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.global.security.CurrentUserId;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserApiController {

	private final UserService userService;

	@GetMapping("/me")
	public ApiResponse<UserResponse> me(@CurrentUserId Long userId) {
		return ApiResponse.ok(userService.getMe(userId));
	}
}
