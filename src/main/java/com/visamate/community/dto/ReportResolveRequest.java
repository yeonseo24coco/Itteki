package com.visamate.community.dto;

import com.visamate.community.entity.ReportTargetType;
import jakarta.validation.constraints.NotNull;

public record ReportResolveRequest(

        @NotNull(message = "대상 종류를 선택해 주세요.")
        ReportTargetType targetType,

        @NotNull(message = "대상을 선택해 주세요.")
        Long targetId,

        @NotNull(message = "처리 방법을 선택해 주세요.")
        Action action
) {
    public enum Action {
        /** 대상 숨김 + 대기 신고 전부 ACCEPTED */
        HIDE,
        /** 대상 복구 + 대기 신고 전부 REJECTED */
        RESTORE
    }
}
