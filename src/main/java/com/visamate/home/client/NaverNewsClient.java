package com.visamate.home.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.visamate.global.config.ClockConfig;
import com.visamate.home.config.HomeProperties;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 네이버 검색 API — 뉴스 (공식 가이드: developers.naver.com/docs/serviceapi/search/news/news.md).
 * GET https://openapi.naver.com/v1/search/news.json?query=&display=&start=1&sort=date
 * 헤더 X-Naver-Client-Id / X-Naver-Client-Secret. 응답 items[]: title, originallink, link, description, pubDate.
 * title은 검색어 부분이 &lt;b&gt;로 감싸지고 HTML 엔티티가 섞여 있어 태그 제거 후 디코드한다.
 * description은 읽지 않는다 (응답 레코드에 필드 자체를 두지 않음).
 */
public class NaverNewsClient {

    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    /** pubDate 예: "Mon, 26 Sep 2016 07:50:00 +0900" */
    private static final DateTimeFormatter PUB_DATE = DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.ENGLISH);

    private final RestClient restClient;
    private final HomeProperties.News properties;

    public NaverNewsClient(RestClient restClient, HomeProperties.News properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    /** 키워드 하나를 최신순으로 검색. 링크가 http/https가 아닌 기사는 뺀다. 실패하면 ExternalApiException */
    public List<NewsArticle> search(String keyword) {
        SearchResponse response;
        try {
            response = restClient.get()
                    .uri(uri -> uri.path("/v1/search/news.json")
                            .queryParam("query", keyword)
                            .queryParam("display", Math.max(1, Math.min(100, properties.displayPerKeyword())))
                            .queryParam("start", 1)
                            .queryParam("sort", "date")
                            .build())
                    .header("X-Naver-Client-Id", properties.clientId())
                    .header("X-Naver-Client-Secret", properties.clientSecret())
                    .retrieve()
                    .body(SearchResponse.class);
        } catch (RestClientException e) {
            throw ExternalApiException.of("네이버 뉴스", e);
        }
        if (response == null || response.items() == null) {
            throw new ExternalApiException("네이버 뉴스 응답 형식 오류");
        }
        List<NewsArticle> articles = new ArrayList<>(response.items().size());
        for (Item item : response.items()) {
            String title = cleanTitle(item.title());
            URI link = pickLink(item.originallink(), item.link());
            if (title.isEmpty() || link == null) {
                continue;
            }
            articles.add(new NewsArticle(title, link.toString(), sourceOf(link), parsePubDate(item.pubDate())));
        }
        return articles;
    }

    /** &lt;b&gt; 같은 태그를 지우고 엔티티(&amp;quot; &amp;#39; …)를 디코드, 공백 정리 */
    static String cleanTitle(String raw) {
        if (raw == null) {
            return "";
        }
        String noTags = TAG.matcher(raw).replaceAll("");
        return SPACES.matcher(HtmlUtils.htmlUnescape(noTags)).replaceAll(" ").strip();
    }

    /** 원문 링크(originallink)를 우선, 없거나 http/https가 아니면 네이버 링크(link) */
    static URI pickLink(String originalLink, String naverLink) {
        URI original = httpUri(originalLink);
        return original != null ? original : httpUri(naverLink);
    }

    private static URI httpUri(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(value.strip());
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null) {
                return null;
            }
            return uri;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String sourceOf(URI link) {
        String host = link.getHost();
        if (host == null || host.isBlank()) {
            return null;
        }
        host = host.toLowerCase(Locale.ROOT);
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    static LocalDateTime parsePubDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return ZonedDateTime.parse(value.strip(), PUB_DATE)
                    .withZoneSameInstant(ClockConfig.SEOUL)
                    .toLocalDateTime();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResponse(List<Item> items) {
    }

    /** description은 의도적으로 매핑하지 않는다 (저작권: 제목·링크·날짜만 사용) */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(String title, String originallink, String link, String pubDate) {
    }
}
