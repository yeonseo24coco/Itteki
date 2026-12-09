package com.visamate.community.dto;

import com.visamate.community.entity.Post;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.entity.PostStatus;

import java.time.LocalDateTime;

public record PostDetailResponse(
        Long id,
        PostCategory category,
        String categoryLabel,
        String title,
        String content,
        PostStatus status,
        String authorNickname,
        boolean mine,
        boolean liked,
        int likeCount,
        int commentCount,
        int viewCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean edited
) {
    /** 카운트는 벌크 update 반영 값을 따로 받는다 (엔티티 필드는 갱신 전 값일 수 있음) */
    public static PostDetailResponse of(Post post, Long viewerId, boolean liked, int likeCount, int commentCount,
                                        int viewCount) {
        return new PostDetailResponse(post.getId(), post.getCategory(), post.getCategory().getLabel(),
                post.getTitle(), post.getContent(), post.getStatus(), post.getAuthor().getNickname(),
                post.isWrittenBy(viewerId), liked, likeCount, commentCount, viewCount,
                post.getCreatedAt(), post.getUpdatedAt(), post.getEditedAt() != null);
    }
}
