package com.visamate.community.service;

import com.visamate.community.dto.CommentCreateRequest;
import com.visamate.community.dto.CommentResponse;
import com.visamate.community.dto.CommentUpdateRequest;
import com.visamate.community.entity.Comment;
import com.visamate.community.entity.Post;
import com.visamate.community.repository.CommentRepository;
import com.visamate.community.repository.PostRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.user.entity.User;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 댓글 (대댓글 1단계). 삭제는 소프트 삭제이고 commentCount는 벌크 update로 증감한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final PostService postService;
    private final UserService userService;

    /**
     * 최상위 댓글 오래된 순 + 각 replies (쿼리 2번: 글 1 + 댓글 전체 1).
     * 삭제된 대댓글과, 남은 대댓글이 없는 삭제된 최상위 댓글은 목록에서 뺀다.
     * 대댓글이 남은 삭제·숨김 댓글은 자리를 지키되 content = null.
     */
    public List<CommentResponse> getComments(Viewer viewer, Long postId) {
        postService.getReadablePost(postId, viewer);
        List<Comment> comments = commentRepository.findAllWithAuthorByPostId(postId);

        Map<Long, List<CommentResponse>> repliesByParent = new LinkedHashMap<>();
        for (Comment comment : comments) {
            if (comment.isReply() && !comment.isDeleted()) {
                // getParent().getId()는 프록시 초기화 없이 FK 값만 읽는다
                repliesByParent.computeIfAbsent(comment.getParent().getId(), id -> new ArrayList<>())
                        .add(CommentResponse.of(comment, viewer.id(), List.of()));
            }
        }
        List<CommentResponse> result = new ArrayList<>();
        for (Comment comment : comments) {
            if (comment.isReply()) {
                continue;
            }
            List<CommentResponse> replies = repliesByParent.getOrDefault(comment.getId(), List.of());
            if (comment.isDeleted() && replies.isEmpty()) {
                continue;
            }
            result.add(CommentResponse.of(comment, viewer.id(), replies));
        }
        return result;
    }

    /** ACTIVE 글에만 쓸 수 있다. parentId가 대댓글이면 원 댓글에 붙는다 (Comment.reply) */
    @Transactional
    public CommentResponse create(Viewer viewer, Long postId, CommentCreateRequest request) {
        Post post = postService.getReadablePost(postId, viewer);
        if (!post.isActive()) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        User author = userService.getUserEntity(viewer.id());
        Comment comment;
        if (request.parentId() == null) {
            comment = Comment.create(post, author, request.content());
        } else {
            Comment parent = commentRepository.findWithPostById(request.parentId())
                    .filter(found -> found.getPost().getId().equals(postId) && !found.isDeleted())
                    .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
            comment = parent.reply(author, request.content());
        }
        commentRepository.save(comment);
        postRepository.incrementCommentCount(postId);
        return CommentResponse.of(comment, viewer.id(), List.of());
    }

    /** 작성자만 */
    @Transactional
    public CommentResponse update(Viewer viewer, Long commentId, CommentUpdateRequest request) {
        Comment comment = getEditableComment(commentId, viewer);
        if (!comment.isWrittenBy(viewer.id())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        comment.edit(request.content());
        return CommentResponse.of(comment, viewer.id(), List.of());
    }

    /** 작성자 또는 관리자. 소프트 삭제 + commentCount -1 */
    @Transactional
    public void delete(Viewer viewer, Long commentId) {
        Comment comment = getEditableComment(commentId, viewer);
        if (!comment.isWrittenBy(viewer.id()) && !viewer.admin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        comment.delete();
        postRepository.decrementCommentCount(comment.getPost().getId()); // 소프트 삭제를 먼저 flush한다
    }

    /** 삭제되지 않았고, 요청자가 소속 글을 볼 수 있는 댓글 */
    private Comment getEditableComment(Long commentId, Viewer viewer) {
        return commentRepository.findWithPostById(commentId)
                .filter(comment -> !comment.isDeleted() && PostService.canRead(comment.getPost(), viewer))
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
    }
}
