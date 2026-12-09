package com.visamate.user.entity;

import com.visamate.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 회원 프로필 (1:1). PK = users.id (@MapsId).
 *
 * User 쪽에 mappedBy 양방향을 두지 않는 이유: OneToOne의 비주인 쪽은 LAZY가 동작하지 않아
 * User를 조회할 때마다 프로필 쿼리가 추가로 나간다. 필요할 때 userId로 직접 조회한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserProfile extends BaseTimeEntity {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private LocalDate birthDate;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Region residenceRegion;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private MilitaryStatus militaryStatus;

    public static UserProfile create(User user) {
        UserProfile profile = new UserProfile();
        profile.user = user;
        return profile;
    }

    public void update(LocalDate birthDate, Region residenceRegion, MilitaryStatus militaryStatus) {
        this.birthDate = birthDate;
        this.residenceRegion = residenceRegion;
        this.militaryStatus = militaryStatus;
    }

    public boolean isMilitaryNotCompleted() {
        return militaryStatus == MilitaryStatus.NOT_COMPLETED;
    }
}
