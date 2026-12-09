package com.visamate.ai.service;

import com.visamate.ai.agent.AiResult;
import com.visamate.ai.agent.ModerationAgent;
import com.visamate.community.dto.ModerationTarget;
import com.visamate.community.entity.ReportTargetType;
import com.visamate.community.service.ReportService;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 신고 1건에 AI 판별 요약을 붙인다. 신고·대상의 상태(숨김/복구)는 절대 바꾸지 않는다 — 판단은 관리자.
 *
 * - 같은 대상의 다른 신고에 이미 요약이 있으면 LLM을 부르지 않고 복사한다 (대상당 1회 호출).
 * - 같은 대상 신고가 동시에 처리되면 대상별 락으로 줄을 세워, 뒤의 것은 앞의 요약을 복사한다.
 * - 시스템 일일 한도 초과·AI 오류면 요약 없이 건너뛴다 (로그만). 관리자 화면은 요약이 없으면 표시하지 않는다.
 * 트랜잭션 없이 부른다 (조회·저장은 ReportService의 짧은 트랜잭션, LLM 호출은 그 밖).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModerationService {

    static final int SUMMARY_MAX_LENGTH = 1000;
    static final String REFUSAL_SUMMARY = "[판별 불가] AI가 이 내용을 판별하지 못했어요. 관리자가 직접 확인해 주세요.";
    private static final int LOCK_STRIPES = 64;

    private final ReportService reportService;
    private final ModerationAgent moderationAgent;
    private final Object[] locks = newLocks();

    public enum Outcome { SUMMARIZED, COPIED, SKIPPED_LIMIT, FAILED, NOT_FOUND }

    public Outcome moderate(Long reportId) {
        ModerationTarget first = reportService.getModerationTarget(reportId).orElse(null);
        if (first == null) {
            return Outcome.NOT_FOUND;
        }
        synchronized (lockFor(first.targetType(), first.targetId())) {
            // 락을 기다리는 동안 다른 신고가 요약을 저장했을 수 있어 다시 읽는다
            ModerationTarget target = reportService.getModerationTarget(reportId).orElse(null);
            if (target == null) {
                return Outcome.NOT_FOUND;
            }
            if (target.existingSummary() != null) {
                reportService.attachAiSummary(reportId, target.existingSummary());
                return Outcome.COPIED;
            }
            AiResult<ModerationAgent.Output> result;
            try {
                result = moderationAgent.judge(target.targetType() == ReportTargetType.POST ? "게시글" : "댓글",
                        target.title(), target.content(), target.reasons());
            } catch (BusinessException e) {
                if (e.getErrorCode() == ErrorCode.AI_DAILY_LIMIT_EXCEEDED) {
                    log.warn("Moderation skipped: system daily limit reached (reportId={})", reportId);
                    return Outcome.SKIPPED_LIMIT;
                }
                log.warn("Moderation failed: {} (reportId={})", e.getErrorCode(), reportId);
                return Outcome.FAILED;
            }
            reportService.attachAiSummary(reportId, result.refused() ? REFUSAL_SUMMARY : format(result.value()));
            return Outcome.SUMMARIZED;
        }
    }

    /** 예: "[위반 가능성 높음] 스팸·광고 — 외부 메신저로 유도하는 홍보 문구가 반복됩니다." */
    static String format(ModerationAgent.Output out) {
        String label = switch (out.verdict()) {
            case LIKELY_VIOLATION -> "[위반 가능성 높음]";
            case UNCLEAR -> "[판단 보류]";
            case LIKELY_OK -> "[위반 가능성 낮음]";
        };
        List<String> categories = out.categories().stream().filter(c -> c != null && !c.isBlank())
                .map(String::strip).distinct().toList();
        String text = label + (categories.isEmpty() ? "" : " " + String.join(", ", categories))
                + " — " + out.summary().strip();
        return text.length() <= SUMMARY_MAX_LENGTH ? text : text.substring(0, SUMMARY_MAX_LENGTH - 1) + "…";
    }

    private Object lockFor(ReportTargetType type, Long targetId) {
        return locks[Math.floorMod((type.name() + ":" + targetId).hashCode(), LOCK_STRIPES)];
    }

    private static Object[] newLocks() {
        Object[] locks = new Object[LOCK_STRIPES];
        for (int i = 0; i < LOCK_STRIPES; i++) {
            locks[i] = new Object();
        }
        return locks;
    }
}
