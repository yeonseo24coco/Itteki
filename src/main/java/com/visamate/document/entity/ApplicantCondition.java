package com.visamate.document.entity;

import com.visamate.user.entity.UserProfile;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 서류 해당자 조건. 체크리스트에서 이 사용자에게 필요한 서류만 걸러낼 때 쓴다.
 * (condition은 MySQL 예약어라 applicantCondition 컬럼으로 저장)
 */
@Getter
@RequiredArgsConstructor
public enum ApplicantCondition {
    ALL("모든 신청자"),
    MILITARY_NOT_COMPLETED("병역 미필자");

    private final String label;

    /**
     * 프로필 정보가 아직 없으면(병역 상태 미입력) 누락보다 과잉이 안전하므로 해당자로 본다.
     */
    public boolean appliesTo(UserProfile profile) {
        return switch (this) {
            case ALL -> true;
            case MILITARY_NOT_COMPLETED -> profile == null
                    || profile.getMilitaryStatus() == null
                    || profile.isMilitaryNotCompleted();
        };
    }
}
