package com.visamate.user.entity;

import com.visamate.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 회원. MySQL·H2에서 user는 예약어라 테이블명은 users.
 * 프로필은 UserProfile이 user의 PK를 공유(@MapsId)하는 단방향 관계로 둔다.
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    /** 인코딩된 비밀번호 */
    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 30)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /** 탈퇴 시각. 탈퇴하면 개인정보를 익명화하고 행은 남긴다 (다른 모듈 FK 보존) */
    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    public static User create(String email, String encodedPassword, String nickname) {
        User user = new User();
        user.email = email;
        user.password = encodedPassword;
        user.nickname = nickname;
        user.role = Role.USER;
        return user;
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    /**
     * 탈퇴: 이메일·닉네임·비밀번호를 복구 불가능한 값으로 바꾼다.
     * 이메일은 유니크 제약을 지키면서 같은 주소로 다시 가입할 수 있도록 id 기반 값으로 바꾼다.
     */
    public void withdraw(String unusableEncodedPassword, LocalDateTime now) {
        this.email = "withdrawn-" + id + "@deleted.invalid";
        this.nickname = "탈퇴한 회원";
        this.password = unusableEncodedPassword;
        this.withdrawnAt = now;
    }

    public boolean isWithdrawn() {
        return withdrawnAt != null;
    }

    /** 관리자 권한 부여 (로컬 데모 관리자 계정·운영 수동 지정용) */
    public void grantAdmin() {
        this.role = Role.ADMIN;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
