package com.visamate.notification.service;

import com.visamate.document.entity.UserDocument;
import com.visamate.document.service.DocumentValidityChecker;
import com.visamate.document.service.UserDocumentService;
import com.visamate.notification.entity.Notification;
import com.visamate.notification.entity.NotificationChannel;
import com.visamate.notification.entity.NotificationType;
import com.visamate.notification.repository.NotificationRepository;
import com.visamate.task.entity.UserTask;
import com.visamate.task.service.UserTaskService;
import com.visamate.visa.entity.UserVisa;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 오늘(Clock) 기준으로 인앱 알림을 만든다.
 * - 미완료 할 일: 마감 7일 전(DUE_IN_7_DAYS), 하루 전(DUE_TOMORROW), 하루 지남(OVERDUE)
 * - 서류: READY + 발급일 + 유효기간 있음 + 소속 할 일 미완료, 만료 7일 전(DOCUMENT_EXPIRING)
 * 정확히 그 날에만 만들고, 같은 dedupKey가 이미 있으면 건너뛴다 (여러 번 실행해도 중복 없음).
 *
 * 쿼리: 할 일 1번 + 서류 2번 + 기존 dedupKey IN 1번 + insert.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationGenerator {

    static final int DUE_SOON_DAYS = 7;
    static final int DOCUMENT_EXPIRING_DAYS = 7;

    private final UserTaskService userTaskService;
    private final UserDocumentService userDocumentService;
    private final NotificationRepository notificationRepository;
    private final Clock clock;

    /** 전체 사용자 (매일 9시 스케줄러, 앱 시작 시) */
    public int generateAll() {
        return generate(null);
    }

    /** 특정 비자 (일정 변경 직후) */
    public int generateForUserVisa(Long userVisaId) {
        return generate(userVisaId);
    }

    private int generate(Long userVisaId) {
        LocalDate today = LocalDate.now(clock);
        List<Notification> candidates = new ArrayList<>();

        LocalDate in7Days = today.plusDays(DUE_SOON_DAYS);
        LocalDate tomorrow = today.plusDays(1);
        LocalDate yesterday = today.minusDays(1);
        for (UserTask task : userTaskService.findOpenDueOn(List.of(in7Days, tomorrow, yesterday), userVisaId)) {
            LocalDate due = task.getDueDate();
            if (due.equals(in7Days)) {
                candidates.add(forTask(task, NotificationType.DUE_IN_7_DAYS, "D7"));
            } else if (due.equals(tomorrow)) {
                candidates.add(forTask(task, NotificationType.DUE_TOMORROW, "D1"));
            } else if (due.equals(yesterday)) {
                candidates.add(forTask(task, NotificationType.OVERDUE, "OVERDUE"));
            }
        }

        LocalDate expiresOn = today.plusDays(DOCUMENT_EXPIRING_DAYS);
        for (UserDocument document : userDocumentService.findReadyExpiringOn(expiresOn, userVisaId)) {
            candidates.add(forDocument(document));
        }
        return saveNew(candidates);
    }

    private int saveNew(List<Notification> candidates) {
        if (candidates.isEmpty()) {
            return 0;
        }
        Set<String> existing = new HashSet<>(notificationRepository.findExistingDedupKeys(
                NotificationChannel.IN_APP, candidates.stream().map(Notification::getDedupKey).toList()));
        List<Notification> fresh = candidates.stream()
                .filter(n -> existing.add(n.getDedupKey()))   // DB에 있거나 이번 후보 안에서 겹치면 제외
                .toList();
        notificationRepository.saveAll(fresh);
        return fresh.size();
    }

    private Notification forTask(UserTask task, NotificationType type, String code) {
        UserVisa visa = task.getUserVisa();
        String taskTitle = task.getTaskTemplate().getTitle();
        LocalDate due = task.getDueDate();
        String message = type == NotificationType.OVERDUE
                ? due + " 마감이 지났어요. 완료했다면 체크해 주세요"
                : due + "까지 해야 해요 (" + visaName(visa) + ")";
        return Notification.inApp(visa.getUser(), type, type.getLabel() + " · " + taskTitle, message,
                visa, task, null, "TASK:" + task.getId() + ":" + code + ":" + due);
    }

    private Notification forDocument(UserDocument document) {
        UserTask task = document.getUserTask();
        UserVisa visa = task.getUserVisa();
        LocalDate expiresOn = DocumentValidityChecker.expiresOn(
                document.getDocumentTemplate().getValidityDays(), document.getIssuedDate());
        NotificationType type = NotificationType.DOCUMENT_EXPIRING;
        return Notification.inApp(visa.getUser(), type,
                type.getLabel() + " · " + document.getDocumentTemplate().getName(),
                expiresOn + "에 만료돼요. 제출 전이라면 다시 발급이 필요할 수 있어요",
                visa, task, document, "DOC:" + document.getId() + ":EXPIRING:" + expiresOn);
    }

    /** 예: "일본 워킹홀리데이" */
    private String visaName(UserVisa visa) {
        return visa.getVisaType().getCountry().getName() + " " + visa.getVisaType().getName();
    }
}
