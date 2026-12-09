package com.visamate.ai.entity;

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

/**
 * AI 채팅 질문·답변 기록. 한 번 저장하면 바꾸지 않는다.
 */
@Entity
@Table(indexes = @Index(name = "idx_chat_history_user", columnList = "user_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatHistory extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AgentType agentType;

    @Column(nullable = false, length = 2000)
    private String question;

    @Lob
    @Column(nullable = false, length = 20000)
    private String answer;

    /** 근거 문서 안에서 답할 수 있었는지. false면 "확인되지 않음"·거절 안내 */
    @Column(nullable = false)
    private boolean answerable;

    /** 답변 근거 출처 목록 (JSON 문자열: [{id, title, url}]) */
    @Lob
    @Column(length = 20000)
    private String sourcesJson;

    public static ChatHistory create(User user, AgentType agentType, String question,
                                     String answer, boolean answerable, String sourcesJson) {
        ChatHistory history = new ChatHistory();
        history.user = user;
        history.agentType = agentType;
        history.question = question;
        history.answer = answer;
        history.answerable = answerable;
        history.sourcesJson = sourcesJson;
        return history;
    }
}
