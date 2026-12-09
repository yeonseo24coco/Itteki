package com.visamate.home.service;

import com.visamate.global.config.ClockConfig;
import com.visamate.home.client.ExternalApiException;
import com.visamate.home.client.NaverNewsClient;
import com.visamate.home.client.NewsArticle;
import com.visamate.home.config.HomeProperties;
import com.visamate.home.dto.NewsResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 홈 뉴스: 설정된 키워드들을 네이버 뉴스 검색(최신순)으로 조회 → 링크 기준 중복 제거 → 최신순 상위 maxItems개.
 * 결과는 cacheTtl(기본 30분) 동안 메모리에 캐시한다. 외부 실패 시 마지막 성공 결과, 그것도 없으면 빈 목록.
 * 키가 없거나 enabled=false면 외부를 부르지 않고 샘플(sample=true)을 돌려준다.
 */
@Slf4j
@Service
public class NewsService {

    private final HomeProperties.News properties;
    private final NaverNewsClient client;
    private final Clock clock;
    private final RefreshingCache<List<NewsResponse.Item>> cache;

    public NewsService(HomeProperties homeProperties, NaverNewsClient client, Clock clock) {
        this.properties = homeProperties.news();
        this.client = client;
        this.clock = clock;
        this.cache = new RefreshingCache<>("네이버 뉴스", clock, properties.cacheTtl(), properties.failureRetry(),
                this::fetch);
        log.info("홈 뉴스: {}", properties.live() ? "네이버 뉴스 검색 API" : "샘플 모드 (NAVER_CLIENT_ID/SECRET 없음 또는 비활성)");
    }

    public NewsResponse getNews() {
        if (!properties.live()) {
            return sample();
        }
        RefreshingCache.Entry<List<NewsResponse.Item>> entry = cache.get();
        if (entry == null) {
            return new NewsResponse(List.of(), null, false);
        }
        return new NewsResponse(entry.value(),
                LocalDateTime.ofInstant(entry.fetchedAt(), ClockConfig.SEOUL), false);
    }

    /** 키워드별로 조회. 하나라도 성공하면 그 결과로 갱신하고, 모두 실패하면 예외 (→ 이전 캐시 유지) */
    private List<NewsResponse.Item> fetch() {
        List<NewsArticle> all = new ArrayList<>();
        int succeeded = 0;
        for (String keyword : properties.keywords()) {
            try {
                all.addAll(client.search(keyword));
                succeeded++;
            } catch (ExternalApiException e) {
                log.warn("네이버 뉴스 키워드 조회 실패: {}", e.getMessage());
            }
        }
        if (succeeded == 0) {
            throw new ExternalApiException("네이버 뉴스: 모든 키워드 조회 실패");
        }
        return merge(all, properties.maxItems());
    }

    /** 링크 기준 중복 제거 → 발행 시각 최신순(시각 없는 기사는 뒤로) → 상위 limit개 */
    static List<NewsResponse.Item> merge(List<NewsArticle> articles, int limit) {
        Map<String, NewsArticle> byLink = new LinkedHashMap<>();
        articles.forEach(article -> byLink.putIfAbsent(article.link(), article));
        return byLink.values().stream()
                .sorted(Comparator.comparing(NewsArticle::publishedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit)
                .map(a -> new NewsResponse.Item(a.title(), a.link(), a.source(), a.publishedAt()))
                .toList();
    }

    private NewsResponse sample() {
        LocalDateTime now = LocalDateTime.now(clock).withSecond(0).withNano(0);
        List<NewsResponse.Item> items = List.of(
                new NewsResponse.Item("[샘플] 일본 워킹홀리데이 비자 신청 일정 안내",
                        "https://example.com/sample-news/1", "example.com", now.minusHours(1)),
                new NewsResponse.Item("[샘플] 일본 입국 시 알아두면 좋은 절차",
                        "https://example.com/sample-news/2", "example.com", now.minusHours(3)),
                new NewsResponse.Item("[샘플] 엔화 환율, 이번 주 흐름은?",
                        "https://example.com/sample-news/3", "example.com", now.minusHours(6)),
                new NewsResponse.Item("[샘플] 일본 비자 서류 준비 체크포인트",
                        "https://example.com/sample-news/4", "example.com", now.minusDays(1)));
        return new NewsResponse(items, now, true);
    }
}
