package com.visamate.community.dto;

import com.visamate.community.entity.Comment;

import java.time.LocalDateTime;
import java.util.List;

/** content는 삭제·숨김이면 null. replies는 최상위 댓글에만 채워지고 대댓글은 빈 목록 */
public record CommentResponse(
        Long id,
        String content,
        boolean deleted,
        boolean hidden,
        String authorNickname,
        boolean mine,
        LocalDateTime createdAt,
        List<CommentResponse> replies
) {
    /** comment.author가 로딩되어 있어야 한다 */
    public static CommentResponse of(Comment comment, Long viewerId, List<CommentResponse> replies) {
        return new CommentResponse(comment.getId(), comment.isVisible() ? comment.getContent() : null,
                comment.isDeleted(), comment.isHidden(), comment.getAuthor().getNickname(),
                comment.isWrittenBy(viewerId), comment.getCreatedAt(), replies);
    }
}
