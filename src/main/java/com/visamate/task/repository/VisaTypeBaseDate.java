package com.visamate.task.repository;

import com.visamate.visa.entity.BaseDateType;

/** 비자 종류가 쓰는 기준일 종류 (집계 쿼리 결과) */
public record VisaTypeBaseDate(Long visaTypeId, BaseDateType baseDateType) {
}
