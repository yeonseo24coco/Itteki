package com.visamate.community.controller;

import com.visamate.community.dto.CodeLabelResponse;
import com.visamate.community.dto.CommentCreateRequest;
import com.visamate.community.dto.CommentResponse;
import com.visamate.community.dto.LikeResponse;
import com.visamate.community.dto.PostDetailResponse;
import com.visamate.community.dto.PostListResponse;
import com.visamate.community.dto.PostWriteRequest;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.service.CommentService;
import com.visamate.community.service.PostService;
import com.visamate.community.service.Viewer;
import com.visamate.global.response.ApiResponse;
import com.visamate.user.service.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostApiController {

    private final PostService postService;
    private final CommentService commentService;

    /** GET /api/posts?category=&q=&page=0&size=20 (ACTIVE만, 최신순) */
    @GetMapping
    public ApiResponse<PostListResponse> list(@AuthenticationPrincipal LoginUser loginUser,
                                              @RequestParam(required = false) PostCategory category,
                                              @RequestParam(required = false) String q,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(postService.getList(Viewer.of(loginUser), category, q, page, size));
    }

    @GetMapping("/categories")
    public ApiResponse<List<CodeLabelResponse>> categories() {
        return ApiResponse.ok(postService.getCategories());
    }

    @GetMapping("/{id}")
    public ApiResponse<PostDetailResponse> detail(@AuthenticationPrincipal LoginUser loginUser,
                                                  @PathVariable Long id) {
        return ApiResponse.ok(postService.getDetail(Viewer.of(loginUser), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostDetailResponse> create(@AuthenticationPrincipal LoginUser loginUser,
                                                  @Valid @RequestBody PostWriteRequest request) {
        return ApiResponse.ok(postService.create(Viewer.of(loginUser), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<PostDetailResponse> update(@AuthenticationPrincipal LoginUser loginUser,
                                                  @PathVariable Long id,
                                                  @Valid @RequestBody PostWriteRequest request) {
        return ApiResponse.ok(postService.update(Viewer.of(loginUser), id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal LoginUser loginUser, @PathVariable Long id) {
        postService.delete(Viewer.of(loginUser), id);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/like")
    public ApiResponse<LikeResponse> like(@AuthenticationPrincipal LoginUser loginUser, @PathVariable Long id) {
        return ApiResponse.ok(postService.like(Viewer.of(loginUser), id));
    }

    @DeleteMapping("/{id}/like")
    public ApiResponse<LikeResponse> unlike(@AuthenticationPrincipal LoginUser loginUser, @PathVariable Long id) {
        return ApiResponse.ok(postService.unlike(Viewer.of(loginUser), id));
    }

    @GetMapping("/{id}/comments")
    public ApiResponse<List<CommentResponse>> comments(@AuthenticationPrincipal LoginUser loginUser,
                                                       @PathVariable Long id) {
        return ApiResponse.ok(commentService.getComments(Viewer.of(loginUser), id));
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommentResponse> createComment(@AuthenticationPrincipal LoginUser loginUser,
                                                      @PathVariable Long id,
                                                      @Valid @RequestBody CommentCreateRequest request) {
        return ApiResponse.ok(commentService.create(Viewer.of(loginUser), id, request));
    }
}
