package com.visamate.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.ai.agent.AiResult;
import com.visamate.ai.agent.WritingReviewAgent;
import com.visamate.ai.dto.WritingCreateRequest;
import com.visamate.ai.dto.WritingDraftResponse;
import com.visamate.ai.dto.WritingDraftSummaryResponse;
import com.visamate.ai.dto.WritingFeedback;
import com.visamate.ai.dto.WritingUpdateRequest;
import com.visamate.ai.entity.WritingDraft;
import com.visamate.ai.repository.WritingDraftRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.user.service.UserService;
import com.visamate.visa.entity.UserVisa;
import com.visamate.visa.service.UserVisaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * 이유서·계획서 초안 저장·수정과 AI 첨삭.
 * 수정(PUT)하면 revision이 오르고 이전 첨삭은 비운다. 첨삭(review)은 LLM 호출을 트랜잭션 밖에서 한다.
 */
@Service
@RequiredArgsConstructor
public class WritingService {

    static final int TITLE_LENGTH = 30;
    static final String REFUSAL_SUMMARY = "이 글은 첨삭할 수 없어요. 비자 신청용 이유서·계획서 내용인지 확인한 뒤 다시 시도해 주세요.";

    private final WritingDraftRepository writingDraftRepository;
    private final WritingReviewAgent writingReviewAgent;
    private final UserService userService;
    private final UserVisaService userVisaService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    @Transactional(readOnly = true)
    public List<WritingDraftSummaryResponse> list(Long userId) {
        return writingDraftRepository.findByUserIdOrderByUpdatedAtDescIdDesc(userId).stream()
                .map(d -> new WritingDraftSummaryResponse(d.getId(), d.getWritingType(),
                        d.getWritingType().getLabel(), title(d.getContent()), d.getRevision(),
                        d.getFeedbackJson() != null, d.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public WritingDraftResponse create(Long userId, WritingCreateRequest request) {
        UserVisa userVisa = request.userVisaId() == null ? null
                : userVisaService.getOwnedEntity(userId, request.userVisaId());   // 남의 비자면 404
        WritingDraft draft = writingDraftRepository.save(WritingDraft.create(
                userService.getUserEntity(userId), userVisa, request.writingType(), request.content()));
        return toResponse(draft);
    }

    @Transactional(readOnly = true)
    public WritingDraftResponse get(Long userId, Long id) {
        return toResponse(getOwned(userId, id));
    }

    @Transactional
    public WritingDraftResponse update(Long userId, Long id, WritingUpdateRequest request) {
        WritingDraft draft = getOwned(userId, id);
        draft.revise(request.content());
        writingDraftRepository.flush();   // updatedAt 반영
        return toResponse(draft);
    }

    /**
     * 첨삭 (클래스·메서드에 @Transactional 없음). 1) 짧은 트랜잭션으로 본문을 읽고 2) 트랜잭션 밖에서 LLM 호출 3) 다시 짧은 트랜잭션으로 저장.
     * 첨삭 중에 본문이 수정됐으면(revision 변경) 낡은 피드백을 저장하지 않는다.
     */
    public WritingDraftResponse review(Long userId, Long id) {
        Snapshot snapshot = transactionTemplate.execute(status -> {
            WritingDraft draft = getOwned(userId, id);
            String visaName = draft.getUserVisa() == null ? null : draft.getUserVisa().getVisaType().getName();
            return new Snapshot(draft.getRevision(), draft.getWritingType().getLabel(), visaName, draft.getContent());
        });

        AiResult<WritingReviewAgent.Output> result = writingReviewAgent.review(
                userId, snapshot.typeLabel(), snapshot.visaName(), snapshot.content());
        WritingFeedback feedback = result.refused()
                ? new WritingFeedback(REFUSAL_SUMMARY, List.of(), List.of())
                : new WritingFeedback(result.value().summary().strip(), result.value().strengths(),
                result.value().improvements().stream()
                        .map(i -> new WritingFeedback.Improvement(i.point(), i.suggestion())).toList());

        return transactionTemplate.execute(status -> {
            WritingDraft draft = getOwned(userId, id);
            if (draft.getRevision() == snapshot.revision()) {
                draft.applyFeedback(toJson(feedback));
                writingDraftRepository.flush();
            }
            return toResponse(draft);
        });
    }

    private WritingDraft getOwned(Long userId, Long id) {
        return writingDraftRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.WRITING_NOT_FOUND));
    }

    private WritingDraftResponse toResponse(WritingDraft draft) {
        return new WritingDraftResponse(draft.getId(), draft.getWritingType(), draft.getWritingType().getLabel(),
                draft.getContent(), draft.getRevision(), fromJson(draft.getFeedbackJson()), draft.getUpdatedAt());
    }

    static String title(String content) {
        String oneLine = content.strip().replaceAll("\\s+", " ");
        return oneLine.length() <= TITLE_LENGTH ? oneLine : oneLine.substring(0, TITLE_LENGTH);
    }

    private String toJson(WritingFeedback feedback) {
        try {
            return objectMapper.writeValueAsString(feedback);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private WritingFeedback fromJson(String json) {
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, WritingFeedback.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private record Snapshot(int revision, String typeLabel, String visaName, String content) {
    }
}
