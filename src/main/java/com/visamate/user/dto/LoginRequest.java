package com.visamate.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Size(max = 100)
        String email,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        @Size(max = 64)
        String password
) {
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=****]";
    }
}
