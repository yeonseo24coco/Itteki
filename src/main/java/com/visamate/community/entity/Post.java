package com.visamate.community.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 커뮤니티 게시글.
 * likeCount/commentCount/viewCount는 목록 조회 성능을 위한 반정규화 값이다.
 * 동시 요청에서 값이 덮어써지지 않도록 엔티티 필드 증감 대신 Repository의 벌크 update 쿼리로 바꾼다.
 */
@Entity
@Table(indexes = @Index(name = "idx_post_category_status", columnList = "category, status"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 20)
    private PostCategory category;

    @Column(nullable = false, length = 200)
    private String title;

    @Lob
    @Column(nullable = false, length = 20000)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PostStatus status;

    @Column(nullable = false)
    private int viewCount;

    @Column(nullable = false)
    private int likeCount;

    @Column(nullable = false)
    private int commentCount;

    /** 작성자가 마지막으로 수정한 시각 (수정한 적 없으면 null). updatedAt은 숨김·복구에도 바뀌어 따로 둔다 */
    private LocalDateTime editedAt;

    public static Post create(User author, PostCategory category, String title, String content) {
        Post post = new Post();
        post.author = author;
        post.category = category;
        post.title = title;
        post.content = content;
        post.status = PostStatus.ACTIVE;
        return post;
    }

    public void edit(PostCategory category, String title, String content, LocalDateTime now) {
        this.category = category;
        this.title = title;
        this.content = content;
        this.editedAt = now;
    }

    public boolean isActive() {
        return status == PostStatus.ACTIVE;
    }

    public boolean isDeleted() {
        return status == PostStatus.DELETED;
    }

    public void hide() {
        this.status = PostStatus.HIDDEN;
    }

    public void restore() {
        this.status = PostStatus.ACTIVE;
    }

    public void delete() {
        this.status = PostStatus.DELETED;
    }

    public boolean isWrittenBy(Long userId) {
        return author.getId().equals(userId);
    }
}
