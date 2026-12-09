package com.visamate.global.security;

import com.visamate.global.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 쿠키(refresh_token)로 동작하거나 쿠키를 심는 인증 엔드포인트(login·refresh·logout)의 CSRF 방어.
 * 1차 방어는 쿠키의 SameSite=Strict이고, 여기서 Origin 헤더가 있으면 같은 출처이거나
 * visamate.security.allowed-origins 에 있는 출처인지 확인한다 (불일치 → 403).
 * Origin이 없는 요청(서버 간 호출·테스트 도구)은 브라우저 CSRF가 아니므로 통과시킨다.
 *
 * Spring 빈으로 등록하지 않는다 (서블릿 필터로 자동 등록되어 두 번 실행되는 것을 막기 위해 SecurityConfig에서 직접 생성).
 */
public class OriginCheckFilter extends OncePerRequestFilter {

    private static final Set<String> PROTECTED_PATHS = Set.of("/api/auth/login", "/api/auth/refresh", "/api/auth/logout");

    private final List<String> allowedOrigins;
    private final JsonAuthHandlers jsonAuthHandlers;

    public OriginCheckFilter(List<String> allowedOrigins, JsonAuthHandlers jsonAuthHandlers) {
        this.allowedOrigins = allowedOrigins;
        this.jsonAuthHandlers = jsonAuthHandlers;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !"POST".equalsIgnoreCase(request.getMethod()) || !PROTECTED_PATHS.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || isAllowed(origin.trim().toLowerCase(Locale.ROOT), request)) {
            chain.doFilter(request, response);
            return;
        }
        jsonAuthHandlers.write(response, ErrorCode.FORBIDDEN);
    }

    private boolean isAllowed(String origin, HttpServletRequest request) {
        if (allowedOrigins.contains(origin)) {
            return true;
        }
        // 요청이 도착한 자기 출처 (Host 헤더 기준, prod는 forward-headers-strategy로 프록시 헤더 반영)
        String scheme = request.getScheme();
        int port = request.getServerPort();
        boolean defaultPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        String self = (scheme + "://" + request.getServerName() + (defaultPort ? "" : ":" + port)).toLowerCase(Locale.ROOT);
        return origin.equals(self);
    }
}
