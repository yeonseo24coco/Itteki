package com.itteki.community.controller;

import com.itteki.community.dto.CommentResponse;
import com.itteki.community.dto.CommentUpdateRequest;
import com.itteki.community.service.CommentService;
import com.itteki.community.service.Viewer;
import com.itteki.global.response.ApiResponse;
import com.itteki.user.service.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 댓글 수정·삭제 (목록·작성은 /api/posts/{id}/comments) */
@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentApiController {

    private final CommentService commentService;

    @PutMapping("/{id}")
    public ApiResponse<CommentResponse> update(@AuthenticationPrincipal LoginUser loginUser, @PathVariable Long id,
                                               @Valid @RequestBody CommentUpdateRequest request) {
        return ApiResponse.ok(commentService.update(Viewer.of(loginUser), id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal LoginUser loginUser, @PathVariable Long id) {
        commentService.delete(Viewer.of(loginUser), id);
        return ApiResponse.ok();
    }
}
