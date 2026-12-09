package com.visamate.home.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 엔화 환율: 100엔당 원화 매매기준율.
 * 외부 조회가 한 번도 성공하지 못했으면 krw·baseDate = null (sample=false).
 */
public record ExchangeRateResponse(String currency, int unit, BigDecimal krw, LocalDate baseDate,
                                   String source, boolean sample) {

    public static final String SOURCE = "한국수출입은행";

    public static ExchangeRateResponse jpy(BigDecimal krw, LocalDate baseDate, boolean sample) {
        return new ExchangeRateResponse("JPY", 100, krw, baseDate, SOURCE, sample);
    }
}
