package com.visamate.visa.dto;

import java.util.List;

/** 관리자 대시보드용 등록 비자 집계: 전체 수와 비자 종류별 수 (많은 순) */
public record VisaStatsResponse(long total, List<TypeCount> byType) {

    public record TypeCount(String name, long count) {
    }
}
