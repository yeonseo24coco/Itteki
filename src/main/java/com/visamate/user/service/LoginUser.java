package com.visamate.user.service;

import com.visamate.user.entity.Role;
import com.visamate.user.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * 인증된 사용자. 요청마다 access token(JWT) 클레임으로 만들어진다 (LoginUserJwtConverter, DB 조회 없음).
 * 엔티티(User) 대신 필요한 값만 담는다. 컨트롤러에서는 @AuthenticationPrincipal LoginUser 로 받는다.
 * password는 UserDetails 호환용으로, 토큰에서 만든 경우 null이다.
 */
@Getter
public class LoginUser implements UserDetails {

    private final Long id;
    private final String email;
    private final String password;
    private final String nickname;
    private final Role role;

    public LoginUser(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.password = user.getPassword();
        this.nickname = user.getNickname();
        this.role = user.getRole();
    }

    /** access token 클레임에서 만든다 (비밀번호 없음) */
    public LoginUser(Long id, String email, String nickname, Role role) {
        this.id = id;
        this.email = email;
        this.password = null;
        this.nickname = nickname;
        this.role = role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getUsername() {
        return email;
    }
}
