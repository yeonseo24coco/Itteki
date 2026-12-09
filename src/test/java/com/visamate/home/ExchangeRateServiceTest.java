package com.visamate.home;

import com.visamate.home.client.EximExchangeClient;
import com.visamate.home.config.HomeProperties;
import com.visamate.home.dto.ExchangeRateResponse;
import com.visamate.home.service.ExchangeRateService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 수출입은행 환율 연동: 실제 호출 없이 MockRestServiceServer로 응답을 흉내 낸다 */
class ExchangeRateServiceTest {

    static final String URL = "https://oapi.koreaexim.go.kr/site/program/financial/exchangeJSON";

    MockRestServiceServer server;

    ExchangeRateService service(MutableClock clock, String authKey) {
        HomeProperties.Exchange exchange = new HomeProperties.Exchange(true, "https://oapi.koreaexim.go.kr", authKey, 7,
                Duration.ofHours(6), Duration.ofMinutes(10), Duration.ofSeconds(4));
        HomeProperties.News newsDisabled = new HomeProperties.News(false, "https://openapi.naver.com", null, null,
                java.util.List.of("x"), 10, 6, Duration.ofMinutes(30), Duration.ofMinutes(5), Duration.ofSeconds(4));
        RestClient.Builder builder = RestClient.builder().baseUrl(exchange.baseUrl());
        server = MockRestServiceServer.bindTo(builder).build();
        return new ExchangeRateService(new HomeProperties(newsDisabled, exchange),
                new EximExchangeClient(builder.build(), exchange), clock);
    }

    static MutableClock clockAt(String instant) {
        return new MutableClock(Instant.parse(instant), ZoneId.of("Asia/Seoul"));
    }

    static String rates(String jpyDealBase) {
        return """
                [{"result":1,"cur_unit":"EUR","ttb":"1,274.04","tts":"1,299.77","deal_bas_r":"1,286.91","bkpr":"1,286",
                  "yy_efee_r":"0","ten_dd_efee_r":"0","kftc_bkpr":"1,286","kftc_deal_bas_r":"1,286.91","cur_nm":"유로"},
                 {"result":1,"cur_unit":"JPY(100)","ttb":"941.53","tts":"960.56","deal_bas_r":"%s","bkpr":"951",
                  "yy_efee_r":"0.96833","ten_dd_efee_r":"0.0242","kftc_bkpr":"951","kftc_deal_bas_r":"951.05","cur_nm":"일본 옌"}]
                """.formatted(jpyDealBase);
    }

    void expectDate(String searchDate, String body) {
        server.expect(requestTo(startsWith(URL)))
                .andExpect(queryParam("authkey", "test-key"))
                .andExpect(queryParam("searchdate", searchDate))
                .andExpect(queryParam("data", "AP01"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("JPY(100) 매매기준율을 쉼표 제거해 숫자로 (평일 당일 데이터)")
    void parsesCommaSeparatedRate() {
        ExchangeRateService service = service(clockAt("2027-01-05T03:00:00Z"), "test-key"); // 화 12:00 KST
        expectDate("20270105", rates("1,012.34"));

        ExchangeRateResponse response = service.getJpyRate();
        server.verify();
        assertThat(response.krw()).isEqualByComparingTo(new BigDecimal("1012.34"));
        assertThat(response.baseDate()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(response.currency()).isEqualTo("JPY");
        assertThat(response.unit()).isEqualTo(100);
        assertThat(response.source()).isEqualTo("한국수출입은행");
        assertThat(response.sample()).isFalse();
    }

    @Test
    @DisplayName("주말(빈 응답 [] / null)이면 하루씩 거슬러 처음 값이 있는 날을 쓰고, 6시간 캐시한다")
    void looksBackOverWeekendAndCaches() {
        MutableClock clock = clockAt("2027-01-03T01:00:00Z"); // 일요일 10:00 KST
        ExchangeRateService service = service(clock, "test-key");
        expectDate("20270103", "[]");
        expectDate("20270102", "null");
        expectDate("20270101", rates("951.05"));

        ExchangeRateResponse response = service.getJpyRate();
        server.verify();
        assertThat(response.baseDate()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(response.krw()).isEqualByComparingTo("951.05");

        server.reset(); // 6시간 안에는 요청 없음
        clock.advance(Duration.ofHours(5));
        assertThat(service.getJpyRate().krw()).isEqualByComparingTo("951.05");
        server.verify();
    }

    @Test
    @DisplayName("최근 7일 모두 비어 있거나 인증 오류(result=3)면 캐시가 없을 때 krw=null (예외 없음), 이전 캐시가 있으면 그 값")
    void failures() {
        MutableClock clock = clockAt("2027-01-05T03:00:00Z");
        ExchangeRateService service = service(clock, "test-key");
        server.expect(ExpectedCount.times(8), requestTo(startsWith(URL)))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        ExchangeRateResponse empty = service.getJpyRate();
        server.verify();
        assertThat(empty.krw()).isNull();
        assertThat(empty.baseDate()).isNull();
        assertThat(empty.sample()).isFalse();

        server.reset();
        clock.advance(Duration.ofMinutes(11));
        expectDate("20270105", rates("1,000.5"));
        assertThat(service.getJpyRate().krw()).isEqualByComparingTo("1000.5");
        server.verify();

        server.reset();
        clock.advance(Duration.ofHours(7));
        server.expect(requestTo(startsWith(URL)))
                .andRespond(withSuccess("[{\"result\":3,\"cur_unit\":null,\"deal_bas_r\":null}]", MediaType.APPLICATION_JSON));
        ExchangeRateResponse fallback = service.getJpyRate();
        server.verify();
        assertThat(fallback.krw()).isEqualByComparingTo("1000.5");
        assertThat(fallback.baseDate()).isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    @DisplayName("키가 없으면 외부를 부르지 않고 샘플 (sample=true)")
    void sampleWithoutKey() {
        ExchangeRateService service = service(clockAt("2027-01-05T03:00:00Z"), null);
        ExchangeRateResponse response = service.getJpyRate();
        server.verify();
        assertThat(response.sample()).isTrue();
        assertThat(response.krw()).isPositive();
        assertThat(response.baseDate()).isEqualTo(LocalDate.of(2027, 1, 5));
    }
}
