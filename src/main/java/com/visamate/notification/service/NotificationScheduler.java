package com.visamate.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 전체 사용자 알림 생성 시점.
 * ① 매일 09:00 (Asia/Seoul) ② 앱 시작 직후 한 번 — 9시에 서버가 꺼져 있었던 날을 보완 (dedupKey로 중복 없음).
 *
 * 생성은 NotificationGenerator의 트랜잭션 하나로 한다. 같은 순간 사용자 요청(비자 등록 등)이 같은 알림을 먼저 만들어
 * 유니크 제약에 걸리면 그 트랜잭션만 롤백되므로, 새 트랜잭션으로 한 번 더 실행한다 (이미 있는 건 건너뜀).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationScheduler {

    private final NotificationGenerator notificationGenerator;

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Seoul")
    public void generateDaily() {
        run("daily");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void generateOnStartup() {
        run("startup");
    }

    void run(String trigger) {
        try {
            int created;
            try {
                created = notificationGenerator.generateAll();
            } catch (DataIntegrityViolationException e) {
                log.info("Notification dedup conflict ({}), retrying once", trigger);
                created = notificationGenerator.generateAll();
            }
            log.info("Generated {} notifications ({})", created, trigger);
        } catch (RuntimeException e) {
            // 스케줄러·앱 시작을 멈추지 않는다. 다음 실행 때 같은 날 분은 다시 만들어진다
            log.error("Notification generation failed ({})", trigger, e);
        }
    }
}
