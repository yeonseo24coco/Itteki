package com.visamate.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.ai.agent.AiResult;
import com.visamate.ai.agent.QnaSourceSelector;
import com.visamate.ai.agent.VisaQnaAgent;
import com.visamate.ai.config.AiProperties;
import com.visamate.ai.dto.QnaHistoryResponse;
import com.visamate.ai.dto.QnaRequest;
import com.visamate.ai.dto.QnaResponse;
import com.visamate.ai.dto.SourceRef;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.ChatHistory;
import com.visamate.ai.repository.ChatHistoryRepository;
import com.visamate.source.service.OfficialSourceService;
import com.visamate.user.service.UserService;
import com.visamate.visa.dto.UserVisaResponse;
import com.visamate.visa.service.UserVisaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 비자 Q&A. 트랜잭션은 짧게 나눠 쓴다: LLM 호출 중에는 DB 커넥션을 잡지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AiQnaService {

    static final String NO_SOURCE_ANSWER =
            "등록된 공식 문서에서 이 질문의 근거를 찾지 못해 답변할 수 없어요. 대사관 등 공식 기관의 안내를 직접 확인해 주세요.";
    static final String REFUSAL_ANSWER = "답변할 수 없는 질문이에요. 비자 준비와 관련된 질문으로 다시 물어봐 주세요.";
    static final String TIMELINE_GUIDE = "내 일정 기준의 정확한 날짜·기한은 타임라인 화면에서 확인해 주세요.";
    private static final Pattern DEADLINE_QUESTION =
            Pattern.compile("기한|마감|언제까지|며칠|몇\\s*일|디데이|d-?day|유효\\s*기간|만료|늦어도", Pattern.CASE_INSENSITIVE);
    private static final int MAX_PAGE_SIZE = 50;

    private final VisaQnaAgent visaQnaAgent;
    private final AiUsageService aiUsageService;
    private final OfficialSourceService officialSourceService;
    private final UserVisaService userVisaService;
    private final UserService userService;
    private final ChatHistoryRepository chatHistoryRepository;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public QnaResponse ask(Long userId, QnaRequest request) {
        String question = request.question().strip();

        List<UserVisaResponse> visas = request.userVisaId() != null
                ? List.of(userVisaService.getMyVisa(userId, request.userVisaId()))   // 남의 비자면 404
                : userVisaService.getMyVisas(userId);
        Set<Long> visaTypeIds = visas.stream().map(UserVisaResponse::visaTypeId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        String visaNames = visas.isEmpty() ? "공통"
                : visas.stream().map(UserVisaResponse::visaTypeName).distinct().collect(Collectors.joining(", "));

        List<VisaQnaAgent.Source> sources = QnaSourceSelector.select(question,
                officialSourceService.findActiveFor(visaTypeIds),
                properties.qna().sourceCharBudget(), properties.qna().maxSources());

        String answer;
        boolean answerable;
        List<SourceRef> cited;
        if (sources.isEmpty()) {
            // 근거가 하나도 없으면 LLM을 부르지 않는다 (비용·한도 차감 없음)
            answer = NO_SOURCE_ANSWER;
            answerable = false;
            cited = List.of();
        } else {
            AiResult<VisaQnaAgent.Output> result = visaQnaAgent.ask(userId, visaNames, sources, question);
            if (result.refused()) {
                answer = REFUSAL_ANSWER;
                answerable = false;
                cited = List.of();
            } else {
                VisaQnaAgent.Output out = result.value();
                answerable = out.answerable();
                answer = out.answer().strip();
                Set<Long> used = Set.copyOf(out.usedSourceIds());
                cited = answerable
                        ? sources.stream().filter(s -> used.contains(s.id()))
                        .map(s -> new SourceRef(s.id(), s.title(), s.url())).toList()
                        : List.of();
            }
        }
        if (!answer.contains("타임라인") && DEADLINE_QUESTION.matcher(question).find()) {
            answer = answer + "\n\n" + TIMELINE_GUIDE;
        }

        String finalAnswer = answer;
        boolean finalAnswerable = answerable;
        Long historyId = transactionTemplate.execute(status -> chatHistoryRepository.save(ChatHistory.create(
                userService.getUserEntity(userId), AgentType.VISA_QNA, question, finalAnswer, finalAnswerable,
                toJson(cited))).getId());
        return new QnaResponse(historyId, answer, answerable, cited, aiUsageService.remaining(userId));
    }

    @Transactional(readOnly = true)
    public QnaHistoryResponse history(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Slice<ChatHistory> slice = chatHistoryRepository.findByUserIdAndAgentType(userId, AgentType.VISA_QNA, pageable);
        return new QnaHistoryResponse(slice.getContent().stream()
                .map(h -> new QnaHistoryResponse.Item(h.getId(), h.getQuestion(), h.getAnswer(), h.isAnswerable(),
                        fromJson(h.getSourcesJson()), h.getCreatedAt()))
                .toList(), slice.hasNext());
    }

    private String toJson(List<SourceRef> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<SourceRef> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<SourceRef>>() {
            });
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
