package com.visamate.ai.service;

import com.visamate.community.service.ReportCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 신고가 커밋된 뒤(롤백되면 실행 안 함) 별도 스레드에서 AI 판별을 붙인다.
 * 신고 API 응답은 LLM을 기다리지 않는다. 실패해도 신고 자체에는 영향이 없다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ModerationEventListener {

    private final ModerationService moderationService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReportCreated(ReportCreatedEvent event) {
        try {
            ModerationService.Outcome outcome = moderationService.moderate(event.reportId());
            log.debug("Moderation {} for reportId={}", outcome, event.reportId());
        } catch (RuntimeException e) {
            log.error("Moderation error (reportId={})", event.reportId(), e);
        }
    }
}
