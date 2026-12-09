package com.visamate.home.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 한일 관련 뉴스 (최대 6건, 최신순). 본문 요약은 담지 않는다 (제목·링크·출처·시각만).
 *
 * @param updatedAt 마지막으로 외부에서 가져온 시각 (Asia/Seoul). 한 번도 성공하지 못했으면 null
 * @param sample    API 키가 없어 샘플 데이터를 보여주는 중이면 true
 */
public record NewsResponse(List<Item> items, LocalDateTime updatedAt, boolean sample) {

    /** @param source 링크 도메인 (예: yna.co.kr). 없으면 null */
    public record Item(String title, String link, String source, LocalDateTime publishedAt) {
    }
}
