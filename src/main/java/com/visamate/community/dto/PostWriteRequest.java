package com.visamate.community.dto;

import com.visamate.community.entity.PostCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 글 작성·수정 공통 */
public record PostWriteRequest(

        @NotNull(message = "카테고리를 선택해 주세요.")
        PostCategory category,

        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 200, message = "제목은 200자 이하로 입력해 주세요.")
        String title,

        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 10000, message = "내용은 10000자 이하로 입력해 주세요.")
        String content
) {
    public PostWriteRequest {
        title = title == null ? null : title.strip();
    }
}
