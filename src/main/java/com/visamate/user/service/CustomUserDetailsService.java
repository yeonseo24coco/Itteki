package com.visamate.user.service;

import com.visamate.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일로 LoginUser를 만든다. JWT 전환 후 로그인은 AuthService가 직접 처리하고,
 * 이 서비스는 테스트(MockMvc .with(user(...)))와 Spring Security 호환용으로 남겨 둔다. 탈퇴 회원은 찾지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return userRepository.findByEmail(UserService.normalizeEmail(email))
                .filter(user -> !user.isWithdrawn())
                .map(LoginUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("user not found"));
    }
}
