package com.itteki.global;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * OpenAPI 스펙을 확인하고, -Dopenapi.out=경로 가 주어지면 파일로 저장한다.
 * 저장은 ./gradlew openApiSpec 으로 실행한다 (frontend/packages/shared/openapi/openapi.json).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiSpecExportTest {

	@Autowired
	MockMvc mockMvc;

	@Test
	void exportSpec() throws Exception {
		String spec = mockMvc.perform(get("/v3/api-docs.yaml"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		assertThat(spec).contains("/api/v1/auth/login", "/api/v1/users/me");

		String out = System.getProperty("openapi.out");
		if (out != null && !out.isBlank()) {
			Path path = Path.of(out);
			Files.createDirectories(path.getParent());
			Files.writeString(path, spec, StandardCharsets.UTF_8);
		}
	}
}
