package com.visamate.home.service;

import com.visamate.home.client.EximExchangeClient;
import com.visamate.home.client.ExternalApiException;
import com.visamate.home.config.HomeProperties;
import com.visamate.home.dto.ExchangeRateResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

/**
 * 엔화(100엔) 매매기준율. 한국수출입은행 API는 비영업일·11시 이전엔 빈 응답이므로
 * 오늘부터 하루씩 거슬러(최대 maxLookbackDays일 전까지) 처음 값이 있는 날을 쓴다.
 * cacheTtl(기본 6시간) 캐시, 실패 시 이전 캐시 → 없으면 krw=null. 키가 없으면 샘플(sample=true).
 */
@Slf4j
@Service
public class ExchangeRateService {

    /** 샘플 모드 값: 실제 환율처럼 보이지만 딱 떨어지는 값 (화면에는 sample 표시) */
    static final BigDecimal SAMPLE_KRW = new BigDecimal("900.00");

    private final HomeProperties.Exchange properties;
    private final EximExchangeClient client;
    private final Clock clock;
    private final RefreshingCache<ExchangeRateResponse> cache;

    public ExchangeRateService(HomeProperties homeProperties, EximExchangeClient client, Clock clock) {
        this.properties = homeProperties.exchange();
        this.client = client;
        this.clock = clock;
        this.cache = new RefreshingCache<>("수출입은행 환율", clock, properties.cacheTtl(), properties.failureRetry(),
                this::fetch);
        log.info("홈 환율: {}", properties.live() ? "한국수출입은행 API" : "샘플 모드 (EXIM_AUTH_KEY 없음 또는 비활성)");
    }

    public ExchangeRateResponse getJpyRate() {
        if (!properties.live()) {
            return ExchangeRateResponse.jpy(SAMPLE_KRW, LocalDate.now(clock), true);
        }
        RefreshingCache.Entry<ExchangeRateResponse> entry = cache.get();
        return entry == null ? ExchangeRateResponse.jpy(null, null, false) : entry.value();
    }

    private ExchangeRateResponse fetch() {
        LocalDate today = LocalDate.now(clock);
        for (int back = 0; back <= properties.maxLookbackDays(); back++) {
            LocalDate date = today.minusDays(back);
            Optional<BigDecimal> rate = client.findJpyRate(date);
            if (rate.isPresent()) {
                return ExchangeRateResponse.jpy(rate.get(), date, false);
            }
        }
        throw new ExternalApiException("수출입은행 환율: 최근 " + properties.maxLookbackDays() + "일 데이터 없음");
    }
}
