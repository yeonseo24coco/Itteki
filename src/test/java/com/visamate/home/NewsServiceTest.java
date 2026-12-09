package com.visamate.home;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.visamate.home.client.NaverNewsClient;
import com.visamate.home.config.HomeProperties;
import com.visamate.home.dto.NewsResponse;
import com.visamate.home.service.NewsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 네이버 뉴스 연동: 실제 호출 없이 MockRestServiceServer로 응답을 흉내 낸다 */
class NewsServiceTest {

    static final String URL = "https://openapi.naver.com/v1/search/news.json";
    static final Instant NOW = Instant.parse("2027-01-05T03:00:00Z"); // 12:00 KST

    final MutableClock clock = new MutableClock(NOW, ZoneId.of("Asia/Seoul"));
    MockRestServiceServer server;

    NewsService service(List<String> keywords, int maxItems, String clientId) {
        HomeProperties.News news = new HomeProperties.News(true, "https://openapi.naver.com", clientId, "secret-x",
                keywords, 10, maxItems, Duration.ofMinutes(30), Duration.ofMinutes(5), Duration.ofSeconds(4));
        HomeProperties properties = new HomeProperties(news, exchangeDisabled());
        RestClient.Builder builder = RestClient.builder().baseUrl(news.baseUrl());
        server = MockRestServiceServer.bindTo(builder).build();
        return new NewsService(properties, new NaverNewsClient(builder.build(), news), clock);
    }

    static HomeProperties.Exchange exchangeDisabled() {
        return new HomeProperties.Exchange(false, "https://oapi.koreaexim.go.kr", null, 7,
                Duration.ofHours(6), Duration.ofMinutes(10), Duration.ofSeconds(4));
    }

    static String item(String title, String originallink, String link, String pubDate) {
        return """
                {"title": "%s", "originallink": "%s", "link": "%s",
                 "description": "본문 요약 SECRET-DESC <b>강조</b>", "pubDate": "%s"}
                """.formatted(title, originallink, link, pubDate);
    }

    static String body(String... items) {
        return """
                {"lastBuildDate": "Tue, 05 Jan 2027 12:00:00 +0900", "total": 100, "start": 1, "display": 10,
                 "items": [%s]}
                """.formatted(String.join(",", items));
    }

    void expectSearch(String keyword, String body) {
        server.expect(requestTo(startsWith(URL)))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("sort", "date"))
                .andExpect(queryParam("display", "10"))
                .andExpect(header("X-Naver-Client-Id", "id-x"))
                .andExpect(header("X-Naver-Client-Secret", "secret-x"))
                .andExpect(request -> assertThat(java.net.URLDecoder.decode(request.getURI().getRawQuery(),
                        java.nio.charset.StandardCharsets.UTF_8)).contains("query=" + keyword))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("태그 제거·엔티티 디코드, originallink 우선, http(s) 아닌 링크 제외, 링크 중복 제거, 최신순 상위 N개, description 미포함")
    void cleansMergesAndOmitsDescription() throws Exception {
        NewsService service = service(List.of("일본 비자", "엔화 환율"), 4, "id-x");
        expectSearch("일본 비자", body(
                item("<b>일본 비자</b> 발급 &quot;간소화&quot; &amp; 확대 &#39;내년&#39;", "https://www.yna.co.kr/view/1",
                        "https://n.news.naver.com/a/1", "Tue, 05 Jan 2027 09:00:00 +0900"),
                item("원문 링크 없는 기사", "", "https://n.news.naver.com/a/2", "Tue, 05 Jan 2027 10:00:00 +0900"),
                item("위험한 링크", "javascript:alert(1)", "ftp://files.example/x", "Tue, 05 Jan 2027 11:00:00 +0900")));
        expectSearch("엔화 환율", body(
                item("같은 기사 다른 제목", "https://www.yna.co.kr/view/1", "https://n.news.naver.com/a/9",
                        "Tue, 05 Jan 2027 09:00:00 +0900"),
                item("<b>엔화</b> 환율 하락", "http://news.example.co.kr/3", "https://n.news.naver.com/a/3",
                        "Sun, 03 Jan 2027 23:00:00 +0000"),
                item("오래된 기사", "https://old.example.com/4", "https://n.news.naver.com/a/4",
                        "Mon, 04 Jan 2027 07:00:00 +0900"),
                item("가장 오래된 기사", "https://old.example.com/5", "https://n.news.naver.com/a/5",
                        "Fri, 01 Jan 2027 07:00:00 +0900")));

        NewsResponse response = service.getNews();
        server.verify();

        assertThat(response.sample()).isFalse();
        assertThat(response.updatedAt()).isEqualTo(LocalDateTime.of(2027, 1, 5, 12, 0));
        assertThat(response.items()).extracting(NewsResponse.Item::title).containsExactly(
                "원문 링크 없는 기사",
                "일본 비자 발급 \"간소화\" & 확대 '내년'",
                "엔화 환율 하락",          // 2027-01-03 23:00Z = 01-04 08:00 KST
                "오래된 기사");
        NewsResponse.Item first = response.items().get(1);
        assertThat(first.link()).isEqualTo("https://www.yna.co.kr/view/1");
        assertThat(first.source()).isEqualTo("yna.co.kr");
        assertThat(first.publishedAt()).isEqualTo(LocalDateTime.of(2027, 1, 5, 9, 0));
        assertThat(response.items().get(0).link()).isEqualTo("https://n.news.naver.com/a/2");
        assertThat(response.items().get(0).source()).isEqualTo("n.news.naver.com");
        assertThat(response.items().get(2).publishedAt()).isEqualTo(LocalDateTime.of(2027, 1, 4, 8, 0));

        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(response);
        assertThat(json).doesNotContain("description").doesNotContain("SECRET-DESC").doesNotContain("<b>");
    }

    @Test
    @DisplayName("캐시: 30분 안에는 외부를 다시 부르지 않고, 지나면 다시 가져온다")
    void cacheTtl() {
        NewsService service = service(List.of("일본 비자"), 6, "id-x");
        expectSearch("일본 비자", body(item("첫 기사", "https://a.example.com/1", "", "Tue, 05 Jan 2027 09:00:00 +0900")));
        assertThat(service.getNews().items()).hasSize(1);
        clock.advance(Duration.ofMinutes(29));
        assertThat(service.getNews().items()).extracting(NewsResponse.Item::title).containsExactly("첫 기사");
        server.verify(); // 요청 1번뿐 (두 번째 요청이 오면 "No further requests expected"로 실패)

        server.reset();
        expectSearch("일본 비자", body(item("새 기사", "https://a.example.com/2", "", "Tue, 05 Jan 2027 12:10:00 +0900")));
        clock.advance(Duration.ofMinutes(2));
        NewsResponse refreshed = service.getNews();
        server.verify();
        assertThat(refreshed.items()).extracting(NewsResponse.Item::title).containsExactly("새 기사");
        assertThat(refreshed.updatedAt()).isEqualTo(LocalDateTime.of(2027, 1, 5, 12, 31));
    }

    @Test
    @DisplayName("외부 실패: 마지막 성공 캐시를 돌려주고, 재시도 대기 시간 동안은 다시 부르지 않는다")
    void failureFallsBackToLastSuccess() {
        NewsService service = service(List.of("일본 비자"), 6, "id-x");
        expectSearch("일본 비자", body(item("성공한 기사", "https://a.example.com/1", "", "Tue, 05 Jan 2027 09:00:00 +0900")));
        service.getNews();
        server.verify();

        server.reset();
        server.expect(requestTo(startsWith(URL))).andRespond(withServerError());
        clock.advance(Duration.ofMinutes(31));
        NewsResponse fallback = service.getNews();
        server.verify();
        assertThat(fallback.items()).extracting(NewsResponse.Item::title).containsExactly("성공한 기사");
        assertThat(fallback.updatedAt()).isEqualTo(LocalDateTime.of(2027, 1, 5, 12, 0));
        assertThat(fallback.sample()).isFalse();

        server.reset(); // 재시도 대기(5분) 중에는 요청이 없어야 한다
        clock.advance(Duration.ofMinutes(4));
        assertThat(service.getNews().items()).hasSize(1);
        server.verify();

        expectSearch("일본 비자", body(item("복구 후 기사", "https://a.example.com/2", "", "Tue, 05 Jan 2027 12:30:00 +0900")));
        clock.advance(Duration.ofMinutes(2));
        assertThat(service.getNews().items()).extracting(NewsResponse.Item::title).containsExactly("복구 후 기사");
        server.verify();
    }

    @Test
    @DisplayName("외부 실패(타임아웃)인데 캐시도 없으면 빈 목록 (예외 없음)")
    void failureWithoutCacheReturnsEmpty() {
        NewsService service = service(List.of("일본 비자"), 6, "id-x");
        server.expect(requestTo(startsWith(URL))).andRespond(withException(new SocketTimeoutException("timeout")));

        NewsResponse response = service.getNews();
        server.verify();
        assertThat(response.items()).isEmpty();
        assertThat(response.updatedAt()).isNull();
        assertThat(response.sample()).isFalse();
    }

    @Test
    @DisplayName("키가 없으면 외부를 부르지 않고 [샘플] 기사 (sample=true)")
    void sampleWithoutKeys() {
        NewsService service = service(List.of("일본 비자"), 6, "");
        NewsResponse response = service.getNews();
        server.verify(); // 요청 없음

        assertThat(response.sample()).isTrue();
        assertThat(response.items()).hasSizeBetween(3, 4)
                .allSatisfy(item -> {
                    assertThat(item.title()).startsWith("[샘플]");
                    assertThat(item.link()).startsWith("https://example.com/");
                });
    }
}
