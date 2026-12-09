package com.visamate.ai.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import com.visamate.visa.entity.UserVisa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이유서·계획서 초안과 AI 첨삭 결과.
 * 본문을 고칠 때마다 revision이 올라가고, 이전 첨삭은 새 본문과 맞지 않으므로 비운다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WritingDraft extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_visa_id")
    private UserVisa userVisa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WritingType writingType;

    @Lob
    @Column(nullable = false, length = 20000)
    private String content;

    /** WritingReviewAgent 결과 (JSON 문자열) */
    @Lob
    @Column(length = 20000)
    private String feedbackJson;

    @Column(nullable = false)
    private int revision;

    public static WritingDraft create(User user, UserVisa userVisa, WritingType writingType, String content) {
        WritingDraft draft = new WritingDraft();
        draft.user = user;
        draft.userVisa = userVisa;
        draft.writingType = writingType;
        draft.content = content;
        draft.revision = 1;
        return draft;
    }

    public void revise(String content) {
        this.content = content;
        this.feedbackJson = null;
        this.revision++;
    }

    public void applyFeedback(String feedbackJson) {
        this.feedbackJson = feedbackJson;
    }

    public boolean isOwnedBy(Long userId) {
        return user.getId().equals(userId);
    }
}
