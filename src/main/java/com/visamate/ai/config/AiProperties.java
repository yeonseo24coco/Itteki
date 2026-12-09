package com.visamate.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

/**
 * visamate.ai.* 설정.
 *
 * mode=fake면 LLM API를 한 번도 부르지 않고 결정적인 가짜 응답을 돌려준다 (local·test 기본).
 * mode=anthropic이면 Claude API를 부른다 (prod 기본). API 키는 설정 파일이 아니라
 * ANTHROPIC_API_KEY 환경변수(또는 SDK 기본 자격 증명 체인)에서만 읽는다.
 */
@ConfigurationProperties(prefix = "visamate.ai")
public record AiProperties(
        @DefaultValue("fake") Mode mode,
        @DefaultValue("claude-haiku-5-5") String model,
        /** Haiku 5.5의 기본 effort는 medium이므로 비용을 줄이려면 low를 명시한다 */
        @DefaultValue("low") String effort,
        @DefaultValue("20") int dailyLimitPerUser,
        /** 시스템 호출(ModerationAgent) 하루 상한. 넘으면 판별을 건너뛴다 */
        @DefaultValue("200") int moderationDailyLimit,
        @DefaultValue("30") int timeoutSeconds,
        @DefaultValue MaxTokens maxTokens,
        @DefaultValue Qna qna,
        @DefaultValue Pricing pricing
) {

    public enum Mode { FAKE, ANTHROPIC }

    /** 에이전트별 응답 상한. thinking도 이 안에서 쓰인다 */
    public record MaxTokens(
            @DefaultValue("800") long qna,
            @DefaultValue("1500") long writing,
            @DefaultValue("400") long phrase,
            @DefaultValue("300") long moderation
    ) {
    }

    /** Q&A 근거 문서 첨부 예산 (임베딩 없이 키워드 점수로 고른다) */
    public record Qna(
            /** 첨부할 근거 본문 글자 수 합계 상한 (한국어 기준 대략 1~1.5자 = 1토큰) */
            @DefaultValue("6000") int sourceCharBudget,
            @DefaultValue("5") int maxSources
    ) {
    }

    /**
     * 관리자 통계의 예상 비용 계산용 단가 (USD / 100만 토큰).
     * 기본값은 Claude Haiku 5.5, 프롬프트 100K 토큰 이하 요율: 입력 $0.10, 출력 $0.50,
     * 캐시 읽기 0.1x = $0.01, 캐시 쓰기(5분 TTL) 1.25x = $0.125. 모델·요율이 바뀌면 설정으로 덮어쓴다.
     */
    public record Pricing(
            @DefaultValue("0.10") BigDecimal inputPerMtok,
            @DefaultValue("0.50") BigDecimal outputPerMtok,
            @DefaultValue("0.01") BigDecimal cacheReadPerMtok,
            @DefaultValue("0.125") BigDecimal cacheWritePerMtok
    ) {
    }
}
