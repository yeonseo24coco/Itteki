package com.visamate.ai.entity;

import com.visamate.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 일본어 문장 생성 결과 캐시. 상황 텍스트를 정규화(앞뒤 공백 제거, 연속 공백 1칸, 소문자)한 값의
 * SHA-256을 키로 쓴다. 같은 상황이면 LLM을 부르지 않고 이 값을 돌려준다 (일일 한도도 차감하지 않음).
 * 사용자와 무관한 공용 캐시라 user를 저장하지 않는다. 모델별로 따로 저장해 가짜(fake) 응답이 실제 모드에 섞이지 않게 한다.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_ai_phrase_cache_key", columnNames = {"cache_key", "model"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiPhraseCache extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 정규화한 상황 텍스트의 SHA-256 (hex 64자) */
    @Column(name = "cache_key", nullable = false, length = 64)
    private String cacheKey;

    /** 정규화한 상황 텍스트 (≤200자) */
    @Column(nullable = false, length = 200)
    private String situation;

    @Column(nullable = false, length = 500)
    private String japanese;

    @Column(nullable = false, length = 1000)
    private String reading;

    @Column(nullable = false, length = 500)
    private String korean;

    @Column(length = 1000)
    private String note;

    /** 생성한 모델 ("fake" 포함). 조회도 현재 모델 기준 */
    @Column(nullable = false, length = 50)
    private String model;

    public static AiPhraseCache create(String cacheKey, String situation, String japanese, String reading,
                                       String korean, String note, String model) {
        AiPhraseCache cache = new AiPhraseCache();
        cache.cacheKey = cacheKey;
        cache.situation = situation;
        cache.japanese = japanese;
        cache.reading = reading;
        cache.korean = korean;
        cache.note = note;
        cache.model = model;
        return cache;
    }
}
