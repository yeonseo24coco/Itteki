package com.visamate.home.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.home.config.HomeProperties;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * 한국수출입은행 현재환율 Open API (공식 명세: koreaexim.go.kr Open API 제공목록 → 현재환율 API).
 * GET https://oapi.koreaexim.go.kr/site/program/financial/exchangeJSON?authkey=&searchdate=yyyyMMdd&data=AP01
 * 응답: [{ result, cur_unit, ttb, tts, deal_bas_r("1,099.44"처럼 쉼표 포함 문자열), ... , cur_nm }]
 * result 1=성공, 2=DATA코드 오류, 3=인증코드 오류(키 파기 포함), 4=일일 한도(1000회) 마감.
 * 비영업일이거나 영업일 11시 이전에 그날 데이터를 요청하면 null(빈 응답)이 온다.
 *
 * 인증키가 쿼리스트링에 들어가므로 URL·예외 메시지를 로그에 남기지 않는다.
 */
public class EximExchangeClient {

    public static final String JPY_UNIT = "JPY(100)";
    private static final DateTimeFormatter SEARCH_DATE = DateTimeFormatter.BASIC_ISO_DATE; // yyyyMMdd
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestClient restClient;
    private final HomeProperties.Exchange properties;

    public EximExchangeClient(RestClient restClient, HomeProperties.Exchange properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    /**
     * 그 날짜의 JPY(100) 매매기준율(원). 그날 데이터가 없으면(주말·공휴일·발표 전) empty.
     * 호출·응답 오류(result ≠ 1 포함)는 ExternalApiException.
     */
    public Optional<BigDecimal> findJpyRate(LocalDate date) {
        String body;
        try {
            body = restClient.get()
                    .uri(uri -> uri.path("/site/program/financial/exchangeJSON")
                            .queryParam("authkey", properties.authKey())
                            .queryParam("searchdate", date.format(SEARCH_DATE))
                            .queryParam("data", "AP01")
                            .build())
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            throw ExternalApiException.of("수출입은행 환율", e);
        }
        return parseJpyRate(body);
    }

    static Optional<BigDecimal> parseJpyRate(String body) {
        if (body == null || body.isBlank()) {
            return Optional.empty();
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(body);
        } catch (Exception e) {
            throw new ExternalApiException("수출입은행 환율 응답 형식 오류");
        }
        if (root == null || root.isNull() || root.isMissingNode()) {
            return Optional.empty();
        }
        if (!root.isArray()) {
            throw new ExternalApiException("수출입은행 환율 응답 형식 오류");
        }
        for (JsonNode row : root) {
            int result = row.path("result").asInt(-1);
            if (result != 1) {
                throw new ExternalApiException("수출입은행 환율 result=" + result);
            }
            if (JPY_UNIT.equals(row.path("cur_unit").asText())) {
                return Optional.of(parseAmount(row.path("deal_bas_r").asText()));
            }
        }
        return Optional.empty();
    }

    /** "1,099.44" → 1099.44 */
    static BigDecimal parseAmount(String value) {
        try {
            BigDecimal amount = new BigDecimal(value.replace(",", "").strip());
            if (amount.signum() <= 0) {
                throw new ExternalApiException("수출입은행 환율 값 오류");
            }
            return amount;
        } catch (NumberFormatException e) {
            throw new ExternalApiException("수출입은행 환율 값 오류");
        }
    }
}
