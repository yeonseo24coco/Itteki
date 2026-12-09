package com.visamate.home.client;

import java.time.LocalDateTime;

/**
 * 정리된 뉴스 기사 한 건. 본문 요약(description)은 저작권 때문에 담지 않는다 (제목·링크·출처·시각만).
 *
 * @param source    링크 도메인 (www. 제외). 없으면 null
 * @param publishedAt Asia/Seoul 기준. 날짜를 해석하지 못하면 null
 */
public record NewsArticle(String title, String link, String source, LocalDateTime publishedAt) {
}
