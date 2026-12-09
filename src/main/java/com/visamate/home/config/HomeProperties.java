package com.visamate.home.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/**
 * visamate.home.* 설정 (홈 화면 외부 연동).
 *
 * 키는 환경변수로만 받는다 (yml에는 ${NAVER_CLIENT_ID:} 같은 자리표시자만). 키가 비어 있거나 enabled=false면
 * 외부 API를 한 번도 부르지 않고 sample=true인 샘플 데이터를 돌려준다 (AI의 fake 모드와 같은 방식).
 */
@ConfigurationProperties(prefix = "visamate.home")
public record HomeProperties(
        @DefaultValue News news,
        @DefaultValue Exchange exchange
) {

    /** 네이버 뉴스 검색 API (https://openapi.naver.com/v1/search/news.json) */
    public record News(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("https://openapi.naver.com") String baseUrl,
            String clientId,
            String clientSecret,
            @DefaultValue({"일본 비자", "워킹홀리데이 일본", "일본 입국", "엔화 환율"}) List<String> keywords,
            /** 키워드당 요청 건수 (API display, 1~100) */
            @DefaultValue("10") int displayPerKeyword,
            /** 응답에 담을 최대 기사 수 */
            @DefaultValue("6") int maxItems,
            @DefaultValue("30m") Duration cacheTtl,
            /** 갱신 실패 후 다시 시도하기까지 기다리는 시간 (그동안은 이전 캐시/빈 목록) */
            @DefaultValue("5m") Duration failureRetry,
            /** 연결·응답 타임아웃 (각각) */
            @DefaultValue("4s") Duration timeout
    ) {

        public boolean live() {
            return enabled && hasText(clientId) && hasText(clientSecret);
        }
    }

    /** 한국수출입은행 현재환율 API (https://oapi.koreaexim.go.kr/site/program/financial/exchangeJSON) */
    public record Exchange(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("https://oapi.koreaexim.go.kr") String baseUrl,
            String authKey,
            /** 오늘 데이터가 없으면(주말·공휴일·11시 이전) 며칠 전까지 거슬러 조회할지 */
            @DefaultValue("7") int maxLookbackDays,
            @DefaultValue("6h") Duration cacheTtl,
            @DefaultValue("10m") Duration failureRetry,
            @DefaultValue("4s") Duration timeout
    ) {

        public boolean live() {
            return enabled && hasText(authKey);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
