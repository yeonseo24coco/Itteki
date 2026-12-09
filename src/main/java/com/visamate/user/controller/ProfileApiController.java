package com.visamate.user.controller;

import com.visamate.global.response.ApiResponse;
import com.visamate.user.dto.ProfileOptionsResponse;
import com.visamate.user.dto.ProfileResponse;
import com.visamate.user.dto.ProfileUpdateRequest;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ProfileApiController {

    private final UserService userService;

    /** 거주지·병역 상태 선택지 */
    @GetMapping("/profile/options")
    public ApiResponse<ProfileOptionsResponse> options() {
        return ApiResponse.ok(ProfileOptionsResponse.create());
    }

    @GetMapping("/users/me/profile")
    public ApiResponse<ProfileResponse> myProfile(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(userService.getProfile(loginUser.getId()));
    }

    /** 프로필 저장 → 등록된 비자의 서류·관할 공관 자동 갱신 (UserProfileChangedEvent) */
    @PutMapping("/users/me/profile")
    public ApiResponse<ProfileResponse> updateProfile(@AuthenticationPrincipal LoginUser loginUser,
                                                      @RequestBody ProfileUpdateRequest request) {
        return ApiResponse.ok(userService.updateProfile(loginUser.getId(), request));
    }
}
