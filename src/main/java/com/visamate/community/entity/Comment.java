package com.visamate.community.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 댓글. parent로 자기 자신을 참조해 대댓글(1단계)을 표현한다.
 * 대댓글이 남아 있을 수 있으므로 삭제는 소프트 삭제.
 */
@Entity
@Table(name = "comments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    /** 최상위 댓글이면 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Comment parent;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(nullable = false)
    private boolean deleted;

    /** 신고 누적·관리자 조치로 숨김 */
    @Column(nullable = false)
    private boolean hidden;

    public static Comment create(Post post, User author, String content) {
        Comment comment = new Comment();
        comment.post = post;
        comment.author = author;
        comment.content = content;
        return comment;
    }

    /** 대댓글은 1단계까지만 허용: 대댓글에 단 답글은 원 댓글에 붙인다. */
    public Comment reply(User author, String content) {
        Comment reply = create(post, author, content);
        reply.parent = this.parent == null ? this : this.parent;
        return reply;
    }

    public void edit(String content) {
        this.content = content;
    }

    public void delete() {
        this.deleted = true;
    }

    public void hide() {
        this.hidden = true;
    }

    public void restore() {
        this.hidden = false;
    }

    /** 다른 사람에게 내용이 보이는 상태 */
    public boolean isVisible() {
        return !deleted && !hidden;
    }

    public boolean isReply() {
        return parent != null;
    }

    public boolean isWrittenBy(Long userId) {
        return author.getId().equals(userId);
    }
}
