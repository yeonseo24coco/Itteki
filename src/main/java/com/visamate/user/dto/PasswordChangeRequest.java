package com.visamate.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @NotBlank(message = "현재 비밀번호를 입력해 주세요.")
        @Size(max = 64)
        String currentPassword,

        /* 가입(SignupRequest)과 같은 규칙 */
        @NotBlank(message = "새 비밀번호를 입력해 주세요.")
        @Size(min = 8, max = 64, message = "비밀번호는 8~64자로 입력해 주세요.")
        @Pattern(regexp = SignupRequest.PASSWORD_PATTERN, message = "비밀번호는 영문과 숫자를 모두 포함해야 합니다.")
        String newPassword
) {
    @Override
    public String toString() {
        return "PasswordChangeRequest[****]";
    }
}
