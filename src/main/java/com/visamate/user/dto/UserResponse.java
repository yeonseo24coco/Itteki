package com.visamate.user.dto;

import com.visamate.user.entity.Role;
import com.visamate.user.entity.User;
import com.visamate.user.service.LoginUser;

public record UserResponse(Long id, String email, String nickname, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole());
    }

    public static UserResponse from(LoginUser loginUser) {
        return new UserResponse(loginUser.getId(), loginUser.getEmail(), loginUser.getNickname(), loginUser.getRole());
    }
}
