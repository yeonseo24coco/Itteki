package com.visamate.ai.controller;

import com.visamate.ai.dto.AiUsageResponse;
import com.visamate.ai.dto.PhraseGenerateRequest;
import com.visamate.ai.dto.PhraseGenerateResponse;
import com.visamate.ai.dto.QnaHistoryResponse;
import com.visamate.ai.dto.QnaRequest;
import com.visamate.ai.dto.QnaResponse;
import com.visamate.ai.dto.WritingCreateRequest;
import com.visamate.ai.dto.WritingDraftResponse;
import com.visamate.ai.dto.WritingDraftSummaryResponse;
import com.visamate.ai.dto.WritingUpdateRequest;
import com.visamate.ai.service.AiPhraseService;
import com.visamate.ai.service.AiQnaService;
import com.visamate.ai.service.AiUsageService;
import com.visamate.ai.service.WritingService;
import com.visamate.global.response.ApiResponse;
import com.visamate.user.service.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI 기능 API. 화면별로 에이전트를 직접 부른다 (의도 분류용 라우터 호출 없음 → LLM 호출 1번 절약).
 * 에러: 429 AI_DAILY_LIMIT_EXCEEDED, 502 AI_RESPONSE_INVALID, 503 AI_UNAVAILABLE, 400 INVALID_INPUT
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiApiController {

    private final AiUsageService aiUsageService;
    private final AiQnaService aiQnaService;
    private final WritingService writingService;
    private final AiPhraseService aiPhraseService;

    @GetMapping("/usage")
    public ApiResponse<AiUsageResponse> usage(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(aiUsageService.getUsage(loginUser.getId()));
    }

    // ---- 비자 Q&A ----

    @PostMapping("/qna")
    public ApiResponse<QnaResponse> ask(@AuthenticationPrincipal LoginUser loginUser,
                                        @Valid @RequestBody QnaRequest request) {
        return ApiResponse.ok(aiQnaService.ask(loginUser.getId(), request));
    }

    @GetMapping("/qna/history")
    public ApiResponse<QnaHistoryResponse> history(@AuthenticationPrincipal LoginUser loginUser,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(aiQnaService.history(loginUser.getId(), page, size));
    }

    // ---- 이유서·계획서 첨삭 ----

    @GetMapping("/writings")
    public ApiResponse<List<WritingDraftSummaryResponse>> writings(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(writingService.list(loginUser.getId()));
    }

    @PostMapping("/writings")
    public ApiResponse<WritingDraftResponse> createWriting(@AuthenticationPrincipal LoginUser loginUser,
                                                           @Valid @RequestBody WritingCreateRequest request) {
        return ApiResponse.ok(writingService.create(loginUser.getId(), request));
    }

    @GetMapping("/writings/{id}")
    public ApiResponse<WritingDraftResponse> writing(@AuthenticationPrincipal LoginUser loginUser,
                                                     @PathVariable Long id) {
        return ApiResponse.ok(writingService.get(loginUser.getId(), id));
    }

    @PutMapping("/writings/{id}")
    public ApiResponse<WritingDraftResponse> updateWriting(@AuthenticationPrincipal LoginUser loginUser,
                                                           @PathVariable Long id,
                                                           @Valid @RequestBody WritingUpdateRequest request) {
        return ApiResponse.ok(writingService.update(loginUser.getId(), id, request));
    }

    @PostMapping("/writings/{id}/review")
    public ApiResponse<WritingDraftResponse> review(@AuthenticationPrincipal LoginUser loginUser,
                                                    @PathVariable Long id) {
        return ApiResponse.ok(writingService.review(loginUser.getId(), id));
    }

    // ---- 일본어 문장 생성 ----

    @PostMapping("/phrases")
    public ApiResponse<PhraseGenerateResponse> phrase(@AuthenticationPrincipal LoginUser loginUser,
                                                      @Valid @RequestBody PhraseGenerateRequest request) {
        return ApiResponse.ok(aiPhraseService.generate(loginUser.getId(), request.situation()));
    }
}
