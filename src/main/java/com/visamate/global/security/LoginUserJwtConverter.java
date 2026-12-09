package com.visamate.global.security;

import com.visamate.user.entity.Role;
import com.visamate.user.service.LoginUser;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/**
 * 검증된 access token 클레임으로 LoginUser principal을 만든다.
 * 그래서 기존 컨트롤러의 @AuthenticationPrincipal LoginUser 가 그대로 동작한다 (DB 조회 없음).
 */
public class LoginUserJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        LoginUser loginUser;
        try {
            loginUser = new LoginUser(
                    Long.valueOf(jwt.getSubject()),
                    jwt.getClaimAsString(JwtTokenProvider.CLAIM_EMAIL),
                    jwt.getClaimAsString(JwtTokenProvider.CLAIM_NICKNAME),
                    Role.valueOf(jwt.getClaimAsString(JwtTokenProvider.CLAIM_ROLE)));
        } catch (RuntimeException e) {
            // 서명은 맞지만 클레임이 비정상 → 500이 아니라 401
            throw new InvalidBearerTokenException("Invalid token claims");
        }
        return UsernamePasswordAuthenticationToken.authenticated(loginUser, null, loginUser.getAuthorities());
    }
}
