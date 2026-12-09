package com.visamate.source.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 공식 문서 등록·수정 (관리자) */
public record AdminSourceRequest(

        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 200, message = "제목은 200자 이하로 입력해 주세요.")
        String title,

        @NotBlank(message = "링크를 입력해 주세요.")
        @Size(max = 500, message = "링크는 500자 이하로 입력해 주세요.")
        @Pattern(regexp = "^https?://\\S+$", message = "링크는 http:// 또는 https://로 시작하는 주소여야 합니다.")
        String url,

        @Size(max = 100, message = "발행 기관은 100자 이하로 입력해 주세요.")
        String publisher,

        /** 비우면 모든 비자 공통 문서 */
        Long visaTypeId,

        @NotBlank(message = "본문을 입력해 주세요.")
        @Size(max = 50000, message = "본문은 50000자 이하로 입력해 주세요.")
        String content,

        @NotNull(message = "확인한 날짜를 입력해 주세요.")
        LocalDate retrievedOn
) {
    public AdminSourceRequest {
        title = title == null ? null : title.strip();
        url = url == null ? null : url.strip();
        publisher = publisher == null || publisher.isBlank() ? null : publisher.strip();
    }
}
