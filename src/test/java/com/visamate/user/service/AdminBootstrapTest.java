package com.visamate.user.service;

import com.visamate.user.dto.LoginRequest;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.dto.WithdrawRequest;
import com.visamate.user.entity.RefreshToken;
import com.visamate.user.entity.Role;
import com.visamate.user.entity.User;
import com.visamate.user.repository.RefreshTokenRepository;
import com.visamate.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static com.visamate.user.service.AdminBootstrap.Result.ACCOUNT_NOT_FOUND;
import static com.visamate.user.service.AdminBootstrap.Result.ADMIN_EXISTS;
import static com.visamate.user.service.AdminBootstrap.Result.NOT_CONFIGURED;
import static com.visamate.user.service.AdminBootstrap.Result.PROMOTED;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AdminBootstrapTest {

    @Autowired AdminBootstrap adminBootstrap;
    @Autowired UserService userService;
    @Autowired AuthService authService;
    @Autowired UserRepository userRepository;
    @Autowired RefreshTokenRepository refreshTokenRepository;

    private static final String PASSWORD = "password123";

    @Test
    @DisplayName("설정 없음 → 아무것도 하지 않는다")
    void notConfigured() {
        Long id = signup("owner@example.com");
        assertThat(adminBootstrap.promote(null)).isEqualTo(NOT_CONFIGURED);
        assertThat(adminBootstrap.promote("  ")).isEqualTo(NOT_CONFIGURED);
        assertThat(role(id)).isEqualTo(Role.USER);
    }

    @Test
    @DisplayName("ADMIN이 없고 가입된 계정이면 승격 (이메일 대소문자·공백 무시) + 기존 refresh token 폐기")
    void promotesExistingAccount() {
        Long id = signup("owner@example.com");
        authService.login(new LoginRequest("owner@example.com", PASSWORD));

        assertThat(adminBootstrap.promote(" Owner@Example.com ")).isEqualTo(PROMOTED);
        assertThat(role(id)).isEqualTo(Role.ADMIN);
        assertThat(refreshTokenRepository.findAll()).isNotEmpty().allMatch(RefreshToken::isRevoked);
    }

    @Test
    @DisplayName("아직 가입하지 않은 이메일 → 경고만, 가입 후 다음 시작에 승격")
    void accountNotFoundYet() {
        assertThat(adminBootstrap.promote("owner@example.com")).isEqualTo(ACCOUNT_NOT_FOUND);
        assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();

        Long id = signup("owner@example.com");
        assertThat(adminBootstrap.promote("owner@example.com")).isEqualTo(PROMOTED);
        assertThat(role(id)).isEqualTo(Role.ADMIN);
    }

    @Test
    @DisplayName("ADMIN이 이미 있으면 환경변수가 남아 있어도 다른 계정을 승격하지 않는다")
    void adminAlreadyExists() {
        Long existingAdmin = signup("first-admin@example.com");
        userService.grantAdmin(existingAdmin);
        Long other = signup("attacker@example.com");

        assertThat(adminBootstrap.promote("attacker@example.com")).isEqualTo(ADMIN_EXISTS);
        assertThat(role(other)).isEqualTo(Role.USER);
        assertThat(role(existingAdmin)).isEqualTo(Role.ADMIN);
    }

    @Test
    @DisplayName("탈퇴한 계정은 승격하지 않는다")
    void withdrawnAccount() {
        Long id = signup("owner@example.com");
        authService.withdraw(id, new WithdrawRequest(PASSWORD));

        assertThat(adminBootstrap.promote("owner@example.com")).isEqualTo(ACCOUNT_NOT_FOUND);
        assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();
    }

    @Test
    @DisplayName("로그용 이메일 마스킹")
    void mask() {
        assertThat(AdminBootstrap.mask("owner@example.com")).isEqualTo("ow***@example.com");
        assertThat(AdminBootstrap.mask("a@example.com")).isEqualTo("a***@example.com");
    }

    private Long signup(String email) {
        return userService.signup(new SignupRequest(email, PASSWORD, "운영자")).id();
    }

    private Role role(Long id) {
        return userRepository.findById(id).map(User::getRole).orElseThrow();
    }
}
