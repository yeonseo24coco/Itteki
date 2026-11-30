package com.itteki.global.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.Map;

/**
 * OpenAPI 스펙 설정. 이 스펙으로 프론트엔드 TS 타입을 생성하므로(packages/shared) 타입 정확도가 중요하다.
 * - 서버 URL을 "/"로 고정해 어느 환경에서 내보내도 같은 스펙이 나오게 한다.
 * - 응답 DTO(*Response)는 모든 필드를 required로 표시한다. 값이 null일 수 있는 필드는
 *   DTO에서 @Schema(types = {"string", "null"}) 처럼 명시한다.
 */
@Configuration
@OpenAPIDefinition(
		info = @Info(title = "Itteki API", version = "v1"),
		servers = @Server(url = "/"),
		security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

	@Bean
	public OpenApiCustomizer responseFieldsRequiredCustomizer() {
		return openApi -> {
			if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
				return;
			}
			for (Map.Entry<String, Schema> entry : openApi.getComponents().getSchemas().entrySet()) {
				String name = entry.getKey();
				Schema<?> schema = entry.getValue();
				boolean responseDto = name.endsWith("Response") && !name.startsWith("ApiResponse");
				if ((responseDto || name.equals("ErrorBody")) && schema.getProperties() != null) {
					schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
				}
			}
		};
	}
}
