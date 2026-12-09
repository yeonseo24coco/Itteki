package com.visamate.phrase.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 표현 즐겨찾기. User—Phrase 다대다를 @ManyToMany 대신 연결 엔티티로 풀었다 (추가 컬럼·조회 조건을 붙이기 쉽다).
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_user_phrase", columnNames = {"user_id", "phrase_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserPhrase extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "phrase_id")
    private Phrase phrase;

    public static UserPhrase create(User user, Phrase phrase) {
        UserPhrase userPhrase = new UserPhrase();
        userPhrase.user = user;
        userPhrase.phrase = phrase;
        return userPhrase;
    }
}
