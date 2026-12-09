package com.visamate.document.dto;

import com.visamate.document.entity.DocumentStatus;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * 서류 체크. NOT_READY면 issuedDate는 무시하고 비운다. 미래 발급일은 서비스에서 막는다 (오늘 = Clock).
 */
public record UserDocumentUpdateRequest(

        @NotNull(message = "서류 상태를 선택해 주세요.")
        DocumentStatus status,

        LocalDate issuedDate
) {
}
