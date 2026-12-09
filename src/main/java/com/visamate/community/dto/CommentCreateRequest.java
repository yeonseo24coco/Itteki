package com.visamate.community.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** parentId가 있으면 대댓글. 대댓글에 단 답글은 원 댓글에 붙는다 (1단계) */
public record CommentCreateRequest(

        @NotBlank(message = "댓글 내용을 입력해 주세요.")
        @Size(max = 1000, message = "댓글은 1000자 이하로 입력해 주세요.")
        String content,

        Long parentId
) {
}
