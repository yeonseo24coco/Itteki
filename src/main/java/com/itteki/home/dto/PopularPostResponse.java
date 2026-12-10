package com.itteki.home.dto;

import com.itteki.community.entity.Post;

public record PopularPostResponse(Long id, String title, String categoryLabel, int likeCount, int commentCount) {

    public static PopularPostResponse from(Post post) {
        return new PopularPostResponse(post.getId(), post.getTitle(), post.getCategory().getLabel(),
                post.getLikeCount(), post.getCommentCount());
    }
}
