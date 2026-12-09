package com.visamate.visa.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자가 등록한 "내 비자". 할 일(UserTask)은 이 엔티티를 기준으로 생성된다.
 *
 * UserTask 컬렉션을 들고 있지 않는다 — task → visa 한 방향 의존만 두어 모듈 순환을 막고,
 * 할 일 조회는 UserTaskRepository에서 userVisaId로 한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserVisa extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visa_type_id")
    private VisaType visaType;

    /** 관할 공관. 거주지를 모르면 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "office_id")
    private Office office;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserVisaStatus status;

    @Embedded
    private BaseDates baseDates;

    public static UserVisa create(User user, VisaType visaType, Office office, BaseDates baseDates) {
        UserVisa userVisa = new UserVisa();
        userVisa.user = user;
        userVisa.visaType = visaType;
        userVisa.office = office;
        userVisa.status = UserVisaStatus.PREPARING;
        userVisa.baseDates = baseDates == null ? BaseDates.empty() : baseDates;
        return userVisa;
    }

    /**
     * 임베디드 컬럼이 전부 null이면 Hibernate가 baseDates 자체를 null로 로딩하므로 빈 값으로 보정한다.
     */
    public BaseDates getBaseDates() {
        return baseDates == null ? BaseDates.empty() : baseDates;
    }

    /**
     * @return 기준일이 실제로 바뀌었으면 true (호출 측에서 마감일·알림 재계산 여부 판단)
     */
    public boolean changeBaseDates(BaseDates newDates) {
        BaseDates next = newDates == null ? BaseDates.empty() : newDates;
        if (getBaseDates().equals(next)) {
            return false;
        }
        this.baseDates = next;
        return true;
    }

    public void assignOffice(Office office) {
        this.office = office;
    }

    public void changeStatus(UserVisaStatus status) {
        this.status = status;
    }

    public boolean isOwnedBy(Long userId) {
        return user.getId().equals(userId);
    }
}
