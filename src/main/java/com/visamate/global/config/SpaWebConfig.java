package com.visamate.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;

/**
 * 운영 빌드(React 결과물이 classpath:/static 에 있을 때)의 정적 파일·SPA 라우팅.
 * - 실제 파일(/assets/index-xxx.js 등)이 있으면 그 파일을 준다.
 * - 없고, /api 도 아니고, 확장자도 없는 경로(/timeline, /login 등)면 index.html을 줘서 React Router가 처리하게 한다.
 * 컨트롤러(/api/**) 매핑이 리소스 핸들러보다 먼저 적용되므로 API와 겹치지 않는다.
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new SpaFallbackResolver());
    }

    private static class SpaFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            if (!resourcePath.isEmpty()) {
                Resource requested = location.createRelative(resourcePath);
                if (requested.exists() && requested.isReadable()) {
                    return requested;
                }
            }
            if (resourcePath.startsWith("api/") || resourcePath.contains(".")) {
                return null; // 404
            }
            Resource index = location.createRelative("index.html");
            return index.exists() && index.isReadable() ? index : null;
        }
    }
}
