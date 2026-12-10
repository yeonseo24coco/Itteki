package com.itteki.user.dto;

import com.itteki.user.entity.Role;
import com.itteki.user.entity.User;
import com.itteki.user.service.LoginUser;

public record UserResponse(Long id, String email, String nickname, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getNickname(), user.getRole());
    }

    public static UserResponse from(LoginUser loginUser) {
        return new UserResponse(loginUser.getId(), loginUser.getEmail(), loginUser.getNickname(), loginUser.getRole());
    }
}
