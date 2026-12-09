package com.visamate.document.service;

import com.visamate.document.dto.UserDocumentResponse;
import com.visamate.document.dto.UserDocumentUpdateRequest;
import com.visamate.document.entity.DocumentStatus;
import com.visamate.document.entity.UserDocument;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.document.repository.UserDocumentRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.task.entity.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 서류 체크(상태·발급일 변경).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserDocumentService {

    private static final Set<TaskStatus> CLOSED_TASKS = EnumSet.of(TaskStatus.DONE, TaskStatus.SKIPPED);

    private final UserDocumentRepository userDocumentRepository;
    private final DocumentTemplateRepository documentTemplateRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Transactional
    public UserDocumentResponse update(Long userId, Long documentId, UserDocumentUpdateRequest request) {
        UserDocument document = userDocumentRepository.findOwned(documentId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DOCUMENT_NOT_FOUND));
        LocalDate today = LocalDate.now(clock);
        if (request.issuedDate() != null && request.issuedDate().isAfter(today)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "발급일은 오늘 이후일 수 없습니다.");
        }
        DocumentStatus beforeStatus = document.getStatus();
        LocalDate beforeIssuedDate = document.getIssuedDate();
        switch (request.status()) {
            case NOT_READY -> document.reset();
            case READY -> document.markReady(request.issuedDate());
            case SUBMITTED -> document.markSubmitted(request.issuedDate());
        }
        if (beforeStatus != document.getStatus() || !Objects.equals(beforeIssuedDate, document.getIssuedDate())) {
            eventPublisher.publishEvent(new DocumentStatusChangedEvent(
                    document.getId(), document.getUserTask().getUserVisa().getId()));
        }
        return UserDocumentResponse.from(document, today);
    }

    /**
     * 알림 생성기용: 준비 완료(READY)·발급일 있음·유효기간 있음·소속 할 일 미완료이고, 만료일이 정확히 expiresOn인 서류.
     * 유효 일수 종류로 발급일 후보를 계산해 IN으로 좁힌다 (쿼리 2번, 할 일·비자·사용자 함께 로딩).
     *
     * @param userVisaId null이면 전체 사용자
     */
    public List<UserDocument> findReadyExpiringOn(LocalDate expiresOn, Long userVisaId) {
        List<LocalDate> issuedDates = documentTemplateRepository.findDistinctValidityDays().stream()
                .map(expiresOn::minusDays)
                .toList();
        if (issuedDates.isEmpty()) {
            return List.of();
        }
        return userDocumentRepository.findWithValidityIssuedOn(DocumentStatus.READY, issuedDates, userVisaId,
                        CLOSED_TASKS).stream()
                .filter(d -> expiresOn.equals(DocumentValidityChecker.expiresOn(
                        d.getDocumentTemplate().getValidityDays(), d.getIssuedDate())))
                .toList();
    }
}
