package com.itteki.user.controller;

import com.itteki.global.response.ApiResponse;
import com.itteki.global.security.CurrentUserId;
import com.itteki.user.dto.UserResponse;
import com.itteki.user.service.UserService;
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
