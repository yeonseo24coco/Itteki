package com.visamate.ai.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * LLM 호출 로그. 비용(토큰)·응답 시간 추적과 사용자별 일일 호출 제한 계산에 쓴다.
 *
 * 사용자 요청 1건 = 로그 1행. LLM을 부르기 전에 "예약"(success=false, IN_PROGRESS)으로 먼저 저장해
 * 동시 요청도 한도 계산에 잡히게 하고, 끝나면 결과·토큰으로 채운다. JSON 파싱 실패로 다시 부른 호출은
 * 같은 행에 토큰을 더하고 attempts를 올린다.
 *
 * 일일 한도는 usage_date(Asia/Seoul 기준 날짜, Clock)로 센다. created_at은 서버 시간대를 따르므로 쓰지 않는다.
 * 사용자 입력·API 키는 기록하지 않는다 (errorMessage는 코드성 문자열만).
 */
@Entity
@Table(indexes = {
        @Index(name = "idx_ai_call_log_user_created", columnList = "user_id, created_at"),
        @Index(name = "idx_ai_call_log_user_date", columnList = "user_id, usage_date")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiCallLog extends BaseTimeEntity {

    public static final String IN_PROGRESS = "IN_PROGRESS";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 시스템 호출(ModerationAgent 등)이면 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AgentType agentType;

    /** 모델 ID. 가짜 클라이언트면 "fake" */
    @Column(nullable = false, length = 50)
    private String model;

    /** 한도 계산 기준 날짜 (Asia/Seoul) */
    @Column(name = "usage_date", nullable = false)
    private LocalDate usageDate;

    private Integer inputTokens;

    private Integer outputTokens;

    private Integer cacheReadTokens;

    private Integer cacheCreationTokens;

    /** LLM을 실제로 부른 횟수 (파싱 실패 재시도 포함) */
    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private long latencyMs;

    @Column(nullable = false)
    private boolean success;

    @Column(length = 500)
    private String errorMessage;

    /** LLM 호출 전 예약. 실패로 끝나지 않으면 finish로 채운다 */
    public static AiCallLog reserve(User user, AgentType agentType, String model, LocalDate usageDate) {
        AiCallLog log = new AiCallLog();
        log.user = user;
        log.agentType = agentType;
        log.model = model;
        log.usageDate = usageDate;
        log.success = false;
        log.errorMessage = IN_PROGRESS;
        return log;
    }

    /**
     * @param errorMessage 성공이면 null, 거절(refusal)처럼 정상 처리된 특이 결과는 코드 문자열
     */
    public void finish(boolean success, int attempts, long latencyMs,
                       long inputTokens, long outputTokens, long cacheReadTokens, long cacheCreationTokens,
                       String errorMessage) {
        this.success = success;
        this.attempts = attempts;
        this.latencyMs = latencyMs;
        this.inputTokens = (int) inputTokens;
        this.outputTokens = (int) outputTokens;
        this.cacheReadTokens = (int) cacheReadTokens;
        this.cacheCreationTokens = (int) cacheCreationTokens;
        this.errorMessage = errorMessage == null ? null
                : errorMessage.substring(0, Math.min(errorMessage.length(), 500));
    }
}
