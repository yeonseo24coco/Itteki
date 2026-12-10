package com.itteki.community.dto;

import com.itteki.community.CommunityPolicy;
import com.itteki.community.entity.Post;
import com.itteki.community.entity.PostCategory;

import java.time.LocalDateTime;

public record PostSummaryResponse(
        Long id,
        PostCategory category,
        String categoryLabel,
        String title,
        String excerpt,
        String authorNickname,
        int likeCount,
        int commentCount,
        int viewCount,
        LocalDateTime createdAt,
        boolean mine
) {
    /** post.author가 로딩되어 있어야 한다 (fetch join) */
    public static PostSummaryResponse of(Post post, Long viewerId) {
        return new PostSummaryResponse(post.getId(), post.getCategory(), post.getCategory().getLabel(),
                post.getTitle(), CommunityPolicy.abbreviate(post.getContent(), CommunityPolicy.EXCERPT_LENGTH),
                post.getAuthor().getNickname(), post.getLikeCount(), post.getCommentCount(), post.getViewCount(),
                post.getCreatedAt(), post.isWrittenBy(viewerId));
    }
}
