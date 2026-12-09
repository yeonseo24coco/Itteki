package com.visamate.ai.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.ai.agent.TextOverlap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 가짜 LLM (local·test 기본). 외부 API를 부르지 않고, 입력에서 결정적으로 만든 그럴듯한 JSON을 돌려준다.
 *
 * - Q&A: 첨부된 근거 문서 중 질문과 글자가 겹치는 문서를 인용하고, 없으면 answerable=false
 * - 첨삭: 글 길이에 따른 고정 형식 피드백
 * - 문장 생성: 고정된 정중체 예문 (+ 상황을 note에 표시)
 *
 * 테스트는 {@link #enqueue}로 다음 응답(거절, 깨진 JSON 등)을 지정할 수 있다.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "visamate.ai", name = "mode", havingValue = "fake", matchIfMissing = true)
public class FakeLlmClient implements LlmClient {

    public static final String MODEL = "fake";

    private static final Pattern SOURCE = Pattern.compile(
            "<source id=\"(\\d+)\"[^>]*>(.*?)</source>", Pattern.DOTALL);
    private static final Pattern QUESTION = Pattern.compile("<question>(.*?)</question>", Pattern.DOTALL);
    private static final Pattern SITUATION = Pattern.compile("<situation>(.*?)</situation>", Pattern.DOTALL);
    private static final Pattern CONTENT = Pattern.compile("<content[^>]*>(.*?)</content>", Pattern.DOTALL);
    private static final Pattern REASON_LINE = Pattern.compile("(?m)^- ");
    private static final List<String> SPAM_WORDS = List.of("광고", "홍보", "오픈채팅", "카톡", "텔레그램", "수익", "http", "www.");
    private static final List<String> ABUSE_WORDS = List.of("바보", "멍청", "꺼져", "병신", "시발");
    private static final Pattern WRITING = Pattern.compile("<writing[^>]*>(.*?)</writing>", Pattern.DOTALL);

    private final ObjectMapper objectMapper;
    private final Deque<LlmResponse> scripted = new ArrayDeque<>();
    private final AtomicInteger callCount = new AtomicInteger();
    private volatile LlmRequest lastRequest;

    public FakeLlmClient(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        log.info("AI mode=fake: LLM API를 호출하지 않고 가짜 응답을 돌려줍니다.");
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        callCount.incrementAndGet();
        lastRequest = request;
        LlmResponse next;
        synchronized (scripted) {
            next = scripted.poll();
        }
        if (next != null) {
            return next;
        }
        String text = toJson(switch (request.agentType()) {
            case VISA_QNA -> qna(request);
            case WRITING_REVIEW -> review(request);
            case PHRASE -> phrase(request);
            case MODERATION -> moderation(request);
            default -> Map.of();
        });
        return new LlmResponse(text, "end_turn", usage(request, text));
    }

    @Override
    public String modelName() {
        return MODEL;
    }

    // ---- 테스트 지원 ----

    /** 다음 호출들이 차례로 돌려줄 응답 */
    public void enqueue(LlmResponse... responses) {
        synchronized (scripted) {
            scripted.addAll(List.of(responses));
        }
    }

    public static LlmResponse refusal() {
        return new LlmResponse("", LlmResponse.STOP_REFUSAL, new LlmUsage(10, 0, 0, 0));
    }

    public static LlmResponse raw(String text) {
        return new LlmResponse(text, "end_turn", new LlmUsage(10, 5, 0, 0));
    }

    public int callCount() {
        return callCount.get();
    }

    public LlmRequest lastRequest() {
        return lastRequest;
    }

    public void reset() {
        synchronized (scripted) {
            scripted.clear();
        }
        callCount.set(0);
        lastRequest = null;
    }

    // ---- 가짜 응답 ----

    private Map<String, Object> qna(LlmRequest request) {
        String question = first(QUESTION, request.userMessage());
        List<Long> used = new ArrayList<>();
        for (LlmRequest.SystemBlock block : request.systemBlocks()) {
            Matcher m = SOURCE.matcher(block.text());
            while (m.find()) {
                if (TextOverlap.score(question, m.group(2)) >= 2) {
                    used.add(Long.parseLong(m.group(1)));
                }
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        if (used.isEmpty()) {
            result.put("answerable", false);
            result.put("answer", "[가짜 응답] 첨부된 공식 문서에서 이 질문의 근거를 찾지 못했어요.");
        } else {
            result.put("answerable", true);
            result.put("answer", "[가짜 응답] 첨부된 공식 문서 " + used.size()
                    + "건을 근거로 한 예시 답변입니다. 실제 AI 연결 전이므로 내용은 공식 출처에서 확인하세요.");
        }
        result.put("usedSourceIds", used);
        return result;
    }

    private Map<String, Object> review(LlmRequest request) {
        String content = first(WRITING, request.userMessage());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", "[가짜 응답] " + content.strip().length() + "자 분량의 글입니다. 실제 AI 연결 전 예시 피드백이에요.");
        result.put("strengths", List.of("지원 동기가 드러나 있어요.", "문장이 정중한 어조로 쓰여 있어요."));
        result.put("improvements", List.of(
                Map.of("point", "구체적인 계획", "suggestion", "체류 중 하고 싶은 일을 시기별로 나눠 적어 보세요."),
                Map.of("point", "마무리", "suggestion", "마지막 문단에 귀국 후 계획을 한두 문장 덧붙여 보세요.")));
        return result;
    }

    private Map<String, Object> phrase(LlmRequest request) {
        String situation = first(SITUATION, request.userMessage()).strip();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("japanese", "すみません、少しお伺いしてもよろしいでしょうか。");
        result.put("reading", "すみません、すこしおうかがいしてもよろしいでしょうか。");
        result.put("korean", "실례합니다, 잠시 여쭤봐도 될까요?");
        result.put("note", "[가짜 응답] '" + situation + "' 상황의 예시 문장이에요. 실제 AI 연결 전 고정 응답입니다.");
        return result;
    }

    /** 금칙어가 있으면 위반 가능성 높음, 신고가 여러 건이면 판단 보류, 아니면 낮음 */
    private Map<String, Object> moderation(LlmRequest request) {
        String content = first(CONTENT, request.userMessage());
        List<String> categories = new ArrayList<>();
        if (SPAM_WORDS.stream().anyMatch(content::contains)) {
            categories.add("스팸·광고");
        }
        if (ABUSE_WORDS.stream().anyMatch(content::contains)) {
            categories.add("욕설·비방");
        }
        long reasonCount = REASON_LINE.matcher(request.userMessage().split("</reasons>")[0]).results().count();
        String verdict = !categories.isEmpty() ? "LIKELY_VIOLATION" : reasonCount >= 2 ? "UNCLEAR" : "LIKELY_OK";
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("verdict", verdict);
        result.put("categories", categories);
        result.put("summary", "[가짜 응답] 금칙어 기준의 예시 판별입니다. 실제 AI 연결 전이므로 관리자가 직접 확인해 주세요.");
        return result;
    }

    private static String first(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text == null ? "" : text);
        return m.find() ? m.group(1) : "";
    }

    private static LlmUsage usage(LlmRequest request, String output) {
        long input = request.userMessage().length();
        for (LlmRequest.SystemBlock block : request.systemBlocks()) {
            input += block.text().length();
        }
        return new LlmUsage(Math.max(1, input / 2), Math.max(1, output.length() / 2), 0, 0);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

}
