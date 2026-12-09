package com.visamate.community.dto;

import com.visamate.community.entity.ReportReason;
import com.visamate.community.entity.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportCreateRequest(

        @NotNull(message = "신고 대상 종류를 선택해 주세요.")
        ReportTargetType targetType,

        @NotNull(message = "신고 대상을 선택해 주세요.")
        Long targetId,

        @NotNull(message = "신고 사유를 선택해 주세요.")
        ReportReason reason,

        @Size(max = 500, message = "상세 내용은 500자 이하로 입력해 주세요.")
        String detail
) {
    public ReportCreateRequest {
        detail = detail == null || detail.isBlank() ? null : detail.strip();
    }
}
