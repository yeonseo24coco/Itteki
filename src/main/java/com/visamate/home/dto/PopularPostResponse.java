package com.visamate.home.dto;

import com.visamate.community.entity.Post;

public record PopularPostResponse(Long id, String title, String categoryLabel, int likeCount, int commentCount) {

    public static PopularPostResponse from(Post post) {
        return new PopularPostResponse(post.getId(), post.getTitle(), post.getCategory().getLabel(),
                post.getLikeCount(), post.getCommentCount());
    }
}
