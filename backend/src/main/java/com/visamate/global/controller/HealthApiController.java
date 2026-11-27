package com.visamate.global.controller;

import com.visamate.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * 웹·앱이 API 연결을 확인할 때 쓰는 공개 엔드포인트.
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthApiController {

	private final Clock clock;

	public HealthApiController(Clock clock) {
		this.clock = clock;
	}

	@GetMapping
	public ApiResponse<HealthResponse> health() {
		return ApiResponse.ok(new HealthResponse("UP", OffsetDateTime.now(clock).toString()));
	}

	public record HealthResponse(String status, String serverTime) {
	}
}
