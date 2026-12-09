package com.visamate.visa.dto;

import jakarta.validation.constraints.NotNull;

/** PATCH .../active 공통 바디 */
public record ActiveRequest(@NotNull(message = "active 값을 입력해 주세요.") Boolean active) {
}
