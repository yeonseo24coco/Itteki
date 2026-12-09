package com.visamate.user.service;

import com.visamate.user.entity.Role;
import com.visamate.user.entity.User;
import com.visamate.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 운영 환경 최초 관리자 승격. 비밀번호는 저장소·환경변수에 두지 않는다.
 *
 * 절차: ① 환경변수 ADMIN_EMAIL 설정 → ② 그 이메일로 일반 회원가입(본인이 비밀번호 결정) → ③ 재시작.
 * 시작 시 ADMIN이 한 명도 없을 때만, 그 이메일의 (탈퇴하지 않은) 계정을 ADMIN으로 올린다.
 * ADMIN이 이미 있으면 환경변수가 남아 있어도 아무것도 하지 않는다 (변수 조작으로 권한을 빼앗거나 추가하지 못하게).
 * 승격된 사용자의 refresh token은 폐기해 다시 로그인하면 role이 반영되게 한다 (기존 access token은 최대 15분 뒤 만료).
 */
@Slf4j
@Component
public class AdminBootstrap {

    public enum Result { NOT_CONFIGURED, ADMIN_EXISTS, ACCOUNT_NOT_FOUND, PROMOTED }

    private final UserRepository userRepository;
    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final String bootstrapAdminEmail;

    public AdminBootstrap(UserRepository userRepository, UserService userService,
                          RefreshTokenService refreshTokenService,
                          @Value("${visamate.security.bootstrap-admin-email:}") String bootstrapAdminEmail) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.refreshTokenService = refreshTokenService;
        this.bootstrapAdminEmail = bootstrapAdminEmail;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        promote(bootstrapAdminEmail);
    }

    @Transactional
    public Result promote(String email) {
        String normalized = UserService.normalizeEmail(email);
        if (normalized == null || normalized.isEmpty()) {
            return Result.NOT_CONFIGURED;
        }
        if (userRepository.existsByRole(Role.ADMIN)) {
            log.debug("Admin bootstrap skipped: an ADMIN already exists");
            return Result.ADMIN_EXISTS;
        }
        Optional<User> user = userRepository.findByEmail(normalized).filter(u -> !u.isWithdrawn());
        if (user.isEmpty()) {
            log.warn("Admin bootstrap pending: no active account for {}. Sign up with that email, then restart.",
                    mask(normalized));
            return Result.ACCOUNT_NOT_FOUND;
        }
        Long userId = user.get().getId();
        userService.grantAdmin(userId);
        refreshTokenService.revokeAll(userId); // 변경을 flush한 뒤 폐기한다
        log.warn("Admin bootstrap: promoted {} (userId={}) to ADMIN. You may now remove ADMIN_EMAIL.",
                mask(normalized), userId);
        return Result.PROMOTED;
    }

    /** ad***@example.com */
    static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        String local = email.substring(0, at);
        return local.substring(0, Math.min(2, local.length())) + "***" + email.substring(at);
    }
}
