package com.visamate.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.global.exception.ErrorCode;
import com.visamate.global.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 미인증·권한 없음을 리다이렉트 대신 ApiResponse JSON으로 응답한다.
 * - 만료된 access token → 401 TOKEN_EXPIRED (프런트가 refresh 후 재시도)
 * - 그 외(토큰 없음·서명 오류·형식 오류) → 401 UNAUTHORIZED
 * 예외 메시지는 응답에 싣지 않는다.
 */
public class JsonAuthHandlers implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public JsonAuthHandlers(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        boolean expired = isExpired(authException);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                expired ? "Bearer error=\"invalid_token\", error_description=\"expired\"" : "Bearer");
        write(response, expired ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHORIZED);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        write(response, ErrorCode.FORBIDDEN);
    }

    public void write(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(code.name(), code.getMessage()));
    }

    private static boolean isExpired(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof JwtValidationException jve) {
                return jve.getErrors().stream()
                        .anyMatch(err -> AccessTokenTimestampValidator.TOKEN_EXPIRED.equals(err.getErrorCode()));
            }
        }
        return false;
    }
}
