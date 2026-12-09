package com.visamate.global.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.global.security.JsonAuthHandlers;
import com.visamate.global.security.LoginUserJwtConverter;
import com.visamate.global.security.OriginCheckFilter;
import com.visamate.global.security.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.time.Duration;
import java.util.List;

/**
 * React(SPA) + JWT(Bearer) 무상태 인증.
 * - access token(15분)은 Authorization: Bearer 헤더, refresh token(14일)은 HttpOnly·SameSite=Strict 쿠키(/api/auth).
 * - 세션·formLogin·CSRF 토큰을 쓰지 않는다. API는 쿠키로 인증하지 않으므로 CSRF 대상이 아니고,
 *   쿠키를 쓰는 login·refresh·logout은 SameSite=Strict + OriginCheckFilter로 막는다.
 * - 화면 경로는 모두 허용하고(React가 라우팅), /api/** 만 인증으로 보호한다.
 * - 미인증·만료·권한 없음은 ApiResponse JSON (401 UNAUTHORIZED / 401 TOKEN_EXPIRED / 403 FORBIDDEN).
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    /**
     * SPA 기준 CSP. 스크립트는 자기 출처만(인라인 금지). React의 style={{}} 는 CSSOM으로 적용되어
     * style-src 'unsafe-inline' 없이 동작하고, Vite 운영 빌드도 인라인 스타일·스크립트를 만들지 않는다.
     * 폰트(Pretendard) CSS·woff2는 jsDelivr에서 받는다.
     */
    static final String CONTENT_SECURITY_POLICY = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' https://cdn.jsdelivr.net",
            "font-src 'self' https://cdn.jsdelivr.net data:",
            "img-src 'self' data:",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    static final String PERMISSIONS_POLICY = String.join(", ",
            "camera=()", "microphone=()", "geolocation=()", "payment=()", "usb=()",
            "magnetometer=()", "gyroscope=()", "accelerometer=()", "display-capture=()");

    @Bean
    @Order(2)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper,
                                                      SecurityProperties properties) throws Exception {
        JsonAuthHandlers jsonAuthHandlers = new JsonAuthHandlers(objectMapper);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(cors -> cors.configurationSource(corsConfigurationSource(properties.allowedOrigins())))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new LoginUserJwtConverter()))
                        .authenticationEntryPoint(jsonAuthHandlers)
                        .accessDeniedHandler(jsonAuthHandlers))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jsonAuthHandlers)
                        .accessDeniedHandler(jsonAuthHandlers))
                // CorsFilter보다 먼저: 허용되지 않은 출처의 login·refresh·logout을 ApiResponse JSON 403으로 거절
                .addFilterBefore(new OriginCheckFilter(properties.allowedOrigins(), jsonAuthHandlers),
                        CorsFilter.class)
                .headers(headers -> {
                    headers.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                            .frameOptions(frame -> frame.deny())
                            .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                            .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", PERMISSIONS_POLICY));
                    // X-Content-Type-Options: nosniff 는 기본 적용
                    if (properties.hsts()) {
                        headers.httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(Duration.ofDays(365).toSeconds()));
                    } else {
                        headers.httpStrictTransportSecurity(hsts -> hsts.disable());
                    }
                });
        return http.build();
    }

    /**
     * 로컬 H2 콘솔 전용 체인 (local 프로필 + 콘솔 활성 시에만). 콘솔은 자기 프레임·인라인 스크립트를 쓰므로
     * 메인 체인의 CSP·frame-ancestors 'none' 대신 같은 출처 프레임만 허용한다. prod에는 존재하지 않는다.
     */
    @Bean
    @Order(1)
    @Profile("local")
    @ConditionalOnProperty(name = "spring.h2.console.enabled", havingValue = "true")
    public SecurityFilterChain h2ConsoleSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/h2-console/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Authorization 헤더에서만 토큰을 읽는다(쿼리 파라미터·폼 금지).
     * /api/auth/** 는 토큰이 필요 없으므로 만료·손상된 토큰이 함께 와도 무시해 로그인·refresh가 막히지 않게 한다.
     */
    private static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return (HttpServletRequest request) -> {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            return path.startsWith("/api/auth/") ? null : delegate.resolve(request);
        };
    }

    /** 허용 출처가 없으면 CORS 헤더를 내지 않는다(= 같은 출처만). 있으면 그 출처만, 자격 증명(쿠키) 포함 허용 */
    private static CorsConfigurationSource corsConfigurationSource(List<String> allowedOrigins) {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        if (!allowedOrigins.isEmpty()) {
            CorsConfiguration config = new CorsConfiguration();
            config.setAllowedOrigins(allowedOrigins);
            config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
            config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
            config.setAllowCredentials(true);
            config.setMaxAge(Duration.ofHours(1));
            source.registerCorsConfiguration("/api/**", config);
        }
        return source;
    }
}
