package com.visamate.ai;

import com.jayway.jsonpath.JsonPath;
import com.visamate.ai.client.FakeLlmClient;
import com.visamate.ai.client.LlmRequest;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.AiCallLog;
import com.visamate.ai.repository.AiCallLogRepository;
import com.visamate.ai.repository.AiPhraseCacheRepository;
import com.visamate.ai.repository.ChatHistoryRepository;
import com.visamate.source.entity.OfficialSource;
import com.visamate.source.repository.OfficialSourceRepository;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.entity.User;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import com.visamate.visa.dto.UserVisaCreateRequest;
import com.visamate.visa.repository.VisaTypeRepository;
import com.visamate.visa.service.UserVisaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AI API (fake 모드: 실제 LLM API를 부르지 않는다).
 * local 프로필이라 SampleDataLoader의 공식 근거 문서(워홀 3, 유학 2, 취업 3, 공통 8 등)가 들어 있다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AiApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired FakeLlmClient fakeLlm;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired UserVisaService userVisaService;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired OfficialSourceRepository officialSourceRepository;
    @Autowired AiCallLogRepository aiCallLogRepository;
    @Autowired ChatHistoryRepository chatHistoryRepository;
    @Autowired AiPhraseCacheRepository aiPhraseCacheRepository;
    @Autowired Clock clock;

    RequestPostProcessor me;
    RequestPostProcessor other;
    LoginUser meUser;
    Long whVisaId;

    @BeforeEach
    void setUp() {
        fakeLlm.reset();
        me = login("ai-me@example.com");
        meUser = (LoginUser) userDetailsService.loadUserByUsername("ai-me@example.com");
        other = login("ai-other@example.com");
        Long whTypeId = visaTypeRepository.findByCode("JP_WORKING_HOLIDAY").orElseThrow().getId();
        whVisaId = userVisaService.register(meUser.getId(), new UserVisaCreateRequest(whTypeId, null)).id();
    }

    // ---- 사용량 ----

    @Test
    @DisplayName("사용량: 처음엔 used 0, limit 20, remaining 20")
    void usageInitial() throws Exception {
        mockMvc.perform(get("/api/ai/usage").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.used").value(0))
                .andExpect(jsonPath("$.data.limit").value(20))
                .andExpect(jsonPath("$.data.remaining").value(20));
    }

    @Test
    @DisplayName("한도: 오늘 호출 수가 한도 이상이면 429 AI_DAILY_LIMIT_EXCEEDED, LLM은 부르지 않는다")
    void dailyLimitExceeded() throws Exception {
        fillToday(20);

        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("AI_DAILY_LIMIT_EXCEEDED"));
        phrase("은행에서 계좌를 만들고 싶어요")
                .andExpect(status().isTooManyRequests());
        writingReviewOfNewDraft()
                .andExpect(status().isTooManyRequests());

        assertThat(fakeLlm.callCount()).isZero();
        mockMvc.perform(get("/api/ai/usage").with(me))
                .andExpect(jsonPath("$.data.used").value(20))
                .andExpect(jsonPath("$.data.remaining").value(0));
    }

    @Test
    @DisplayName("한도: 19번 쓴 상태면 1번 더 되고, 그 다음은 429")
    void dailyLimitBoundary() throws Exception {
        fillToday(19);

        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.remaining").value(0));
        qna("워킹홀리데이 계획서는요?", whVisaId)
                .andExpect(status().isTooManyRequests());
        assertThat(fakeLlm.callCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("한도는 사용자별이고, 어제 기록은 세지 않는다")
    void dailyLimitPerUserAndDay() throws Exception {
        User meEntity = userService.getUserEntity(meUser.getId());
        for (int i = 0; i < 20; i++) {
            aiCallLogRepository.save(AiCallLog.reserve(meEntity, AgentType.PHRASE, "fake", today().minusDays(1)));
        }
        mockMvc.perform(get("/api/ai/usage").with(me)).andExpect(jsonPath("$.data.used").value(0));

        fillToday(20);
        phrase("편의점에서 봉투가 필요할 때").andExpect(status().isTooManyRequests());
        mockMvc.perform(post("/api/ai/phrases").with(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situation\":\"편의점에서 봉투가 필요할 때\"}"))
                .andExpect(status().isOk());
    }

    // ---- Q&A ----

    @Test
    @DisplayName("Q&A: 내 비자 종류 + 공통 근거만 첨부하고, 인용한 근거를 sources로 돌려주며 로그·기록을 남긴다")
    void qnaAnswerWithSources() throws Exception {
        OfficialSource whDocuments = sourceByTitle("주한 일본대사관 워킹홀리데이 사증 안내(제출자료)");
        OfficialSource studentOnly = sourceByTitle("ISA 재류자격 「留学」(유학)");
        OfficialSource workOnly = sourceByTitle("ISA 재류자격 「技術・人文知識・国際業務」");

        String body = qna("워킹홀리데이 사유서와 계획서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answerable").value(true))
                .andExpect(jsonPath("$.data.remaining").value(19))
                .andReturn().getResponse().getContentAsString();

        List<Integer> sourceIds = JsonPath.read(body, "$.data.sources[*].id");
        assertThat(sourceIds).contains(whDocuments.getId().intValue());
        assertThat(sourceIds).doesNotContain(studentOnly.getId().intValue(), workOnly.getId().intValue());
        assertThat((String) JsonPath.read(body, "$.data.sources[0].url")).startsWith("http");

        // 프롬프트: [시스템 프롬프트][근거 묶음] 둘 다 캐시 표시, 질문은 user 메시지에만
        LlmRequest request = fakeLlm.lastRequest();
        assertThat(request.systemBlocks()).hasSize(2).allMatch(LlmRequest.SystemBlock::cache);
        String sourceBlock = request.systemBlocks().get(1).text();
        assertThat(sourceBlock).contains("<source id=\"" + whDocuments.getId() + "\"")
                .doesNotContain("<source id=\"" + studentOnly.getId() + "\"")
                .doesNotContain("<source id=\"" + workOnly.getId() + "\"")
                .doesNotContain("어떻게 쓰나요");
        assertThat(request.systemBlocks().get(0).text()).contains("데이터").contains("직접 계산하거나 추측하지 않는다");
        assertThat(request.userMessage()).contains("<question>").contains("어떻게 쓰나요");
        assertThat(request.maxTokens()).isEqualTo(800);
        assertThat(request.jsonSchema()).containsEntry("additionalProperties", false);

        List<AiCallLog> logs = aiCallLogRepository.findByUserIdOrderByIdAsc(meUser.getId());
        assertThat(logs).hasSize(1);
        AiCallLog log = logs.get(0);
        assertThat(log.getAgentType()).isEqualTo(AgentType.VISA_QNA);
        assertThat(log.getModel()).isEqualTo("fake");
        assertThat(log.isSuccess()).isTrue();
        assertThat(log.getErrorMessage()).isNull();
        assertThat(log.getAttempts()).isEqualTo(1);
        assertThat(log.getInputTokens()).isPositive();
        assertThat(log.getOutputTokens()).isPositive();
        assertThat(log.getUsageDate()).isEqualTo(today());

        Long historyId = ((Number) JsonPath.read(body, "$.data.historyId")).longValue();
        assertThat(chatHistoryRepository.findById(historyId)).get()
                .satisfies(h -> assertThat(h.isAnswerable()).isTrue());
    }

    @Test
    @DisplayName("Q&A: 근거 문서와 겹치는 내용이 없으면 LLM을 부르지 않고 answerable=false, sources 빈 배열 (한도 차감 없음)")
    void qnaNotAnswerable() throws Exception {
        qna("zzzz qqqq xxxx", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answerable").value(false))
                .andExpect(jsonPath("$.data.sources.length()").value(0))
                .andExpect(jsonPath("$.data.remaining").value(20));
        assertThat(fakeLlm.callCount()).isZero();
    }

    @Test
    @DisplayName("Q&A: 첨부할 근거가 하나도 없으면 LLM을 부르지 않고 answerable=false (한도 차감 없음)")
    void qnaNoSourcesSkipsLlm() throws Exception {
        officialSourceRepository.findAll().forEach(OfficialSource::deactivate);
        officialSourceRepository.flush();

        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answerable").value(false))
                .andExpect(jsonPath("$.data.historyId").isNumber())
                .andExpect(jsonPath("$.data.remaining").value(20));
        assertThat(fakeLlm.callCount()).isZero();
    }

    @Test
    @DisplayName("Q&A: 기한 질문이면 타임라인 확인 안내를 붙인다")
    void qnaDeadlineGuide() throws Exception {
        qna("워킹홀리데이 서류는 언제까지 준비해야 하나요?", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answer").value(org.hamcrest.Matchers.containsString("타임라인")));
    }

    @Test
    @DisplayName("Q&A: userVisaId 없으면 내 모든 비자 종류 기준, 남의 비자면 404")
    void qnaVisaScope() throws Exception {
        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", null).andExpect(status().isOk());
        assertThat(fakeLlm.lastRequest().systemBlocks().get(1).text()).contains("워킹홀리데이");

        mockMvc.perform(post("/api/ai/qna").with(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"질문\",\"userVisaId\":" + whVisaId + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("VISA_NOT_FOUND"));
    }

    @Test
    @DisplayName("Q&A 기록: 최신순, size로 자르고 hasNext")
    void qnaHistory() throws Exception {
        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId).andExpect(status().isOk());
        qna("zzzz qqqq xxxx", whVisaId).andExpect(status().isOk());

        mockMvc.perform(get("/api/ai/qna/history?page=0&size=1").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].question").value("zzzz qqqq xxxx"))
                .andExpect(jsonPath("$.data.items[0].answerable").value(false))
                .andExpect(jsonPath("$.data.items[0].createdAt").exists())
                .andExpect(jsonPath("$.data.hasNext").value(true));
        mockMvc.perform(get("/api/ai/qna/history?page=1&size=1").with(me))
                .andExpect(jsonPath("$.data.items[0].answerable").value(true))
                .andExpect(jsonPath("$.data.items[0].sources[0].url").exists())
                .andExpect(jsonPath("$.data.hasNext").value(false));
        mockMvc.perform(get("/api/ai/qna/history").with(other))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    // ---- 거절·잘못된 응답 ----

    @Test
    @DisplayName("refusal: 503이 아니라 200 + '답변할 수 없는 질문이에요', 로그는 REFUSAL")
    void qnaRefusal() throws Exception {
        fakeLlm.enqueue(FakeLlmClient.refusal());

        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answerable").value(false))
                .andExpect(jsonPath("$.data.answer").value(org.hamcrest.Matchers.startsWith("답변할 수 없는 질문이에요")))
                .andExpect(jsonPath("$.data.sources.length()").value(0))
                .andExpect(jsonPath("$.data.remaining").value(19));

        AiCallLog log = aiCallLogRepository.findByUserIdOrderByIdAsc(meUser.getId()).get(0);
        assertThat(log.isSuccess()).isTrue();
        assertThat(log.getErrorMessage()).isEqualTo("REFUSAL");
        assertThat(fakeLlm.callCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("JSON 파싱 실패: 1번만 다시 부르고 또 실패하면 502 AI_RESPONSE_INVALID (한도는 1회 차감)")
    void invalidJsonRetriedOnceThen502() throws Exception {
        fakeLlm.enqueue(FakeLlmClient.raw("이건 JSON이 아님"), FakeLlmClient.raw("{\"answer\":\"필드 누락\"}"));

        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error.code").value("AI_RESPONSE_INVALID"));

        assertThat(fakeLlm.callCount()).isEqualTo(2);
        List<AiCallLog> logs = aiCallLogRepository.findByUserIdOrderByIdAsc(meUser.getId());
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).isSuccess()).isFalse();
        assertThat(logs.get(0).getAttempts()).isEqualTo(2);
        assertThat(logs.get(0).getErrorMessage()).isEqualTo("INVALID_RESPONSE");
        assertThat(logs.get(0).getInputTokens()).isEqualTo(20);   // 두 번의 사용량 합산
        mockMvc.perform(get("/api/ai/usage").with(me)).andExpect(jsonPath("$.data.used").value(1));
        mockMvc.perform(get("/api/ai/qna/history").with(me)).andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    @DisplayName("JSON 파싱 실패 1회 후 재시도가 성공하면 200, attempts=2")
    void invalidJsonThenSuccess() throws Exception {
        fakeLlm.enqueue(FakeLlmClient.raw("{broken"));

        qna("워킹홀리데이 이유서는 어떻게 쓰나요?", whVisaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answerable").value(true));
        AiCallLog log = aiCallLogRepository.findByUserIdOrderByIdAsc(meUser.getId()).get(0);
        assertThat(log.isSuccess()).isTrue();
        assertThat(log.getAttempts()).isEqualTo(2);
    }

    @Test
    @DisplayName("max_tokens로 잘린 응답도 잘못된 응답으로 보고 재시도한다")
    void truncatedResponseRetried() throws Exception {
        fakeLlm.enqueue(new com.visamate.ai.client.LlmResponse("{\"japanese\":\"すみ", "max_tokens",
                new com.visamate.ai.client.LlmUsage(5, 400, 0, 0)));

        phrase("병원에서 접수할 때").andExpect(status().isOk());
        assertThat(fakeLlm.callCount()).isEqualTo(2);
    }

    // ---- 일본어 문장 생성 ----

    @Test
    @DisplayName("문장 생성: 같은 상황(공백·대소문자만 다름)은 DB 캐시 — LLM 미호출, 한도 미차감, 로그 없음")
    void phraseCache() throws Exception {
        phrase("은행에서 계좌를 만들고 싶어요 ATM")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cached").value(false))
                .andExpect(jsonPath("$.data.japanese").isNotEmpty())
                .andExpect(jsonPath("$.data.reading").isNotEmpty())
                .andExpect(jsonPath("$.data.korean").isNotEmpty())
                .andExpect(jsonPath("$.data.remaining").value(19));

        phrase("  은행에서   계좌를 만들고 싶어요 atm ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cached").value(true))
                .andExpect(jsonPath("$.data.remaining").value(19));

        assertThat(fakeLlm.callCount()).isEqualTo(1);
        assertThat(aiCallLogRepository.findByUserIdOrderByIdAsc(meUser.getId())).hasSize(1);
        assertThat(fakeLlm.lastRequest().maxTokens()).isEqualTo(400);

        // 한도를 다 써도 캐시 적중은 된다 (다른 사용자)
        mockMvc.perform(post("/api/ai/phrases").with(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situation\":\"은행에서 계좌를 만들고 싶어요 ATM\"}"))
                .andExpect(jsonPath("$.data.cached").value(true))
                .andExpect(jsonPath("$.data.remaining").value(20));
    }

    @Test
    @DisplayName("문장 생성: reading이 히라가나가 아니면(가타카나·한자) 잘못된 응답으로 보고 재시도")
    void phraseReadingMustBeHiragana() throws Exception {
        fakeLlm.enqueue(FakeLlmClient.raw(
                "{\"japanese\":\"口座を作りたいです。\",\"reading\":\"口座をつくりたいです。\",\"korean\":\"계좌를 만들고 싶어요.\",\"note\":\"\"}"));

        phrase("은행 계좌 개설")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reading").value("すみません、すこしおうかがいしてもよろしいでしょうか。"));
        assertThat(fakeLlm.callCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("문장 생성: refusal은 정상 응답 형태, 캐시하지 않는다")
    void phraseRefusalNotCached() throws Exception {
        fakeLlm.enqueue(FakeLlmClient.refusal());
        long before = aiPhraseCacheRepository.count();

        phrase("거절될 상황")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.korean").value("답변할 수 없는 요청이에요."))
                .andExpect(jsonPath("$.data.cached").value(false));
        assertThat(aiPhraseCacheRepository.count()).isEqualTo(before);

        phrase("거절될 상황").andExpect(jsonPath("$.data.cached").value(false));
        assertThat(fakeLlm.callCount()).isEqualTo(2);
    }

    // ---- 첨삭 ----

    @Test
    @DisplayName("첨삭: 저장 → 리뷰(피드백 채움) → 수정하면 revision+1, 피드백 비움")
    void writingLifecycle() throws Exception {
        String content = "저는 일본 문화를 직접 경험하고 싶어서 워킹홀리데이를 신청합니다. 현지에서 일하며 일본어 실력도 키우고 싶습니다.";
        String body = mockMvc.perform(post("/api/ai/writings").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"writingType\":\"REASON_LETTER\",\"content\":\"" + content + "\",\"userVisaId\":" + whVisaId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.writingType").value("REASON_LETTER"))
                .andExpect(jsonPath("$.data.writingTypeLabel").value("이유서"))
                .andExpect(jsonPath("$.data.revision").value(1))
                .andExpect(jsonPath("$.data.feedback").isEmpty())
                .andExpect(jsonPath("$.data.updatedAt").exists())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.data.id")).longValue();
        assertThat(fakeLlm.callCount()).isZero();   // 저장은 LLM 호출 없음

        mockMvc.perform(post("/api/ai/writings/{id}/review", id).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedback.summary").isNotEmpty())
                .andExpect(jsonPath("$.data.feedback.strengths.length()").value(2))
                .andExpect(jsonPath("$.data.feedback.improvements[0].point").isNotEmpty())
                .andExpect(jsonPath("$.data.feedback.improvements[0].suggestion").isNotEmpty())
                .andExpect(jsonPath("$.data.revision").value(1));
        assertThat(fakeLlm.lastRequest().userMessage()).contains("type=\"이유서\"").contains("visa=\"워킹홀리데이\"");
        assertThat(fakeLlm.lastRequest().maxTokens()).isEqualTo(1500);

        mockMvc.perform(get("/api/ai/writings").with(me))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].reviewed").value(true))
                .andExpect(jsonPath("$.data[0].title").value(content.substring(0, 30)))
                .andExpect(jsonPath("$.data[0].writingTypeLabel").value("이유서"));

        mockMvc.perform(put("/api/ai/writings/{id}", id).with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"고친 본문\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.revision").value(2))
                .andExpect(jsonPath("$.data.content").value("고친 본문"))
                .andExpect(jsonPath("$.data.feedback").isEmpty());

        mockMvc.perform(get("/api/ai/writings/{id}", id).with(me))
                .andExpect(jsonPath("$.data.feedback").isEmpty())
                .andExpect(jsonPath("$.data.revision").value(2));
        mockMvc.perform(get("/api/ai/writings").with(me))
                .andExpect(jsonPath("$.data[0].reviewed").value(false))
                .andExpect(jsonPath("$.data[0].title").value("고친 본문"));
        mockMvc.perform(get("/api/ai/usage").with(me)).andExpect(jsonPath("$.data.used").value(1));
    }

    @Test
    @DisplayName("첨삭 refusal: 200 + 첨삭할 수 없다는 피드백")
    void writingReviewRefusal() throws Exception {
        fakeLlm.enqueue(FakeLlmClient.refusal());
        writingReviewOfNewDraft()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.feedback.summary").value(org.hamcrest.Matchers.startsWith("이 글은 첨삭할 수 없어요")))
                .andExpect(jsonPath("$.data.feedback.improvements.length()").value(0));
    }

    @Test
    @DisplayName("남의 초안은 조회·수정·첨삭 모두 404 WRITING_NOT_FOUND, LLM 미호출")
    void othersDraft404() throws Exception {
        long id = createDraft(me, "내 글");

        mockMvc.perform(get("/api/ai/writings/{id}", id).with(other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("WRITING_NOT_FOUND"));
        mockMvc.perform(put("/api/ai/writings/{id}", id).with(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"남의 글 수정\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/ai/writings/{id}/review", id).with(other))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/ai/writings").with(other))
                .andExpect(jsonPath("$.data.length()").value(0));
        mockMvc.perform(get("/api/ai/writings/{id}", 999_999L).with(me))
                .andExpect(status().isNotFound());
        assertThat(fakeLlm.callCount()).isZero();

        // 남의 비자에 연결해 저장할 수 없다
        mockMvc.perform(post("/api/ai/writings").with(other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"writingType\":\"ACTIVITY_PLAN\",\"content\":\"계획\",\"userVisaId\":" + whVisaId + "}"))
                .andExpect(status().isNotFound());
    }

    // ---- 입력 검증 ----

    @Test
    @DisplayName("입력 길이: 질문 500자·상황 200자·글 5000자 초과, 빈 값, 잘못된 글 종류는 400 INVALID_INPUT (LLM 미호출)")
    void inputValidation() throws Exception {
        qna("가".repeat(501), whVisaId).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        qna("   ", whVisaId).andExpect(status().isBadRequest());
        phrase("가".repeat(201)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        phrase("").andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/ai/writings").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"writingType\":\"REASON_LETTER\",\"content\":\"" + "가".repeat(5001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        mockMvc.perform(post("/api/ai/writings").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"writingType\":\"RESUME\",\"content\":\"본문\"}"))
                .andExpect(status().isBadRequest());
        long id = createDraft(me, "본문");
        mockMvc.perform(put("/api/ai/writings/{id}", id).with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + "가".repeat(5001) + "\"}"))
                .andExpect(status().isBadRequest());

        // 경계값은 통과
        qna("가".repeat(500), whVisaId).andExpect(status().isOk());
        phrase("가".repeat(200)).andExpect(status().isOk());
        assertThat(fakeLlm.callCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("인증 없이 /api/ai/** 는 401")
    void requiresAuth() throws Exception {
        mockMvc.perform(get("/api/ai/usage")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/ai/phrases").contentType(MediaType.APPLICATION_JSON)
                .content("{\"situation\":\"x\"}")).andExpect(status().isUnauthorized());
    }

    // ---- helpers ----

    private ResultActions qna(String question, Long userVisaId) throws Exception {
        String visa = userVisaId == null ? "" : ",\"userVisaId\":" + userVisaId;
        return mockMvc.perform(post("/api/ai/qna").with(me).contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"" + question + "\"" + visa + "}"));
    }

    private ResultActions phrase(String situation) throws Exception {
        return mockMvc.perform(post("/api/ai/phrases").with(me).contentType(MediaType.APPLICATION_JSON)
                .content("{\"situation\":\"" + situation + "\"}"));
    }

    private ResultActions writingReviewOfNewDraft() throws Exception {
        long id = createDraft(me, "워킹홀리데이 이유서 초안입니다.");
        return mockMvc.perform(post("/api/ai/writings/{id}/review", id).with(me));
    }

    private long createDraft(RequestPostProcessor who, String content) throws Exception {
        String body = mockMvc.perform(post("/api/ai/writings").with(who).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"writingType\":\"REASON_LETTER\",\"content\":\"" + content + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private void fillToday(int count) {
        User meEntity = userService.getUserEntity(meUser.getId());
        for (int i = 0; i < count; i++) {
            aiCallLogRepository.save(AiCallLog.reserve(meEntity, AgentType.PHRASE, "fake", today()));
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private OfficialSource sourceByTitle(String title) {
        return officialSourceRepository.findAll().stream()
                .filter(s -> s.getTitle().equals(title))
                .findFirst().orElseThrow();
    }

    private RequestPostProcessor login(String email) {
        userService.signup(new SignupRequest(email, "password123", "tester"));
        return user((LoginUser) userDetailsService.loadUserByUsername(email));
    }
}
