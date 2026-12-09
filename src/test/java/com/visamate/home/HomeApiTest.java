package com.visamate.home;

import com.jayway.jsonpath.JsonPath;
import com.visamate.community.entity.Post;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.repository.PostRepository;
import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.phrase.entity.Phrase;
import com.visamate.phrase.entity.PhraseCategory;
import com.visamate.phrase.repository.PhraseRepository;
import com.visamate.phrase.service.PhraseService;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.entity.UserTask;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.task.repository.UserTaskRepository;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.CountryRepository;
import com.visamate.visa.repository.StageRepository;
import com.visamate.visa.repository.VisaTypeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 홈 화면 API. 오늘 = 2027-01-01(Asia/Seoul) 고정. 뉴스·환율은 외부 호출 없이 샘플 모드(enabled=false)로만 확인한다
 * (실제 외부 연동 로직은 NewsServiceTest·ExchangeRateServiceTest에서 MockRestServiceServer로 검증).
 */
@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "visamate.home.news.enabled=false",
        "visamate.home.exchange.enabled=false"
})
@AutoConfigureMockMvc
@Transactional
@Import(HomeApiTest.FixedClockConfig.class)
class HomeApiTest {

    static final LocalDate TODAY = LocalDate.of(2027, 1, 1);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired CountryRepository countryRepository;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired StageRepository stageRepository;
    @Autowired TaskTemplateRepository taskTemplateRepository;
    @Autowired DocumentTemplateRepository documentTemplateRepository;
    @Autowired UserTaskRepository userTaskRepository;
    @Autowired PhraseRepository phraseRepository;
    @Autowired PhraseService phraseService;
    @Autowired PostRepository postRepository;
    @Autowired EntityManager entityManager;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired com.visamate.home.config.HomeProperties homeProperties;

    Long meId;
    RequestPostProcessor me;

    @BeforeEach
    void setUp() {
        UserResponse user = userService.signup(new SignupRequest("home@example.com", "password123", "홈사용자"));
        meId = user.id();
        me = user((LoginUser) userDetailsService.loadUserByUsername("home@example.com"));
    }

    // ---------- summary ----------

    @Test
    @DisplayName("summary: 비자가 없으면 visa·progress·documents = null, upcomingTasks = []")
    void summaryWithoutVisa() throws Exception {
        mockMvc.perform(get("/api/home/summary").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.visa").value(nullValue()))
                .andExpect(jsonPath("$.data.progress").value(nullValue()))
                .andExpect(jsonPath("$.data.documents").value(nullValue()))
                .andExpect(jsonPath("$.data.upcomingTasks", hasSize(0)));
    }

    @Test
    @DisplayName("summary: 최근 비자 기준 D-day, 진행률, 서류 준비율, 지났거나 7일 이내 미완료 할 일 마감순 3개")
    void summaryWithVisa() throws Exception {
        VisaType visaType = createVisaType();
        registerVisa(visaType.getId(), null); // 먼저 등록한 비자 (요약 대상 아님)
        long visaId = registerVisa(visaType.getId(), "2027-01-11");

        List<UserTask> tasks = userTaskRepository.findTimeline(visaId);
        UserTask done = byTitle(tasks, "지난 일 (완료)");
        done.complete(LocalDateTime.of(2026, 12, 20, 10, 0));
        UserTask overdue = byTitle(tasks, "서류 준비");
        overdue.getDocuments().get(0).markReady(LocalDate.of(2026, 12, 1));
        overdue.getDocuments().get(1).markSubmitted(null);
        entityManager.flush();
        entityManager.clear();

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        mockMvc.perform(get("/api/home/summary").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.visa.id").value(visaId))
                .andExpect(jsonPath("$.data.visa.visaTypeName").value("홈 테스트 비자"))
                .andExpect(jsonPath("$.data.visa.countryName").isNotEmpty())
                .andExpect(jsonPath("$.data.visa.statusLabel").value("신청 준비"))
                .andExpect(jsonPath("$.data.visa.departureDate").value("2027-01-11"))
                .andExpect(jsonPath("$.data.visa.daysUntilDeparture").value(10))
                .andExpect(jsonPath("$.data.progress.closed").value(1))
                .andExpect(jsonPath("$.data.progress.total").value(7))
                .andExpect(jsonPath("$.data.documents.prepared").value(2))
                .andExpect(jsonPath("$.data.documents.total").value(3))
                // 지남(-20) → 오늘(0) → 5일 남음. 7일 남은 것은 3개 제한으로, 8일·완료·기한 없음은 조건으로 빠진다
                .andExpect(jsonPath("$.data.upcomingTasks[*].title", contains("서류 준비", "오늘 마감", "5일 남음")))
                .andExpect(jsonPath("$.data.upcomingTasks[*].daysLeft", contains(-20, 0, 5)))
                .andExpect(jsonPath("$.data.upcomingTasks[*].overdue", contains(true, false, false)))
                .andExpect(jsonPath("$.data.upcomingTasks[0].dueDate").value("2026-12-12"));

        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }

    @Test
    @DisplayName("summary: 출국일 미정이면 departureDate·daysUntilDeparture = null, 마감 없는 할 일은 upcoming에서 빠진다")
    void summaryWithoutDeparture() throws Exception {
        VisaType visaType = createVisaType();
        registerVisa(visaType.getId(), null);

        mockMvc.perform(get("/api/home/summary").with(me))
                .andExpect(jsonPath("$.data.visa.departureDate").value(nullValue()))
                .andExpect(jsonPath("$.data.visa.daysUntilDeparture").value(nullValue()))
                .andExpect(jsonPath("$.data.upcomingTasks", hasSize(0)))
                .andExpect(jsonPath("$.data.progress.total").value(7));
    }

    // ---------- phrase of the day ----------

    @Test
    @DisplayName("오늘의 표현: 날짜마다 결정적(epochDay % 개수, id 순), 하루가 바뀌면 다음 표현, favorite 반영")
    void phraseOfTheDay() throws Exception {
        phraseRepository.save(Phrase.create(PhraseCategory.BANK, null, "홈 테스트 1", "안녕하세요", "こんにちは", "こんにちは", 1));
        phraseRepository.save(Phrase.create(PhraseCategory.BANK, null, "홈 테스트 2", "감사합니다", "ありがとう", "ありがとう", 2));
        List<Long> ids = phraseRepository.findAllIdsOrderById();
        Long expected = ids.get((int) Math.floorMod(TODAY.toEpochDay(), (long) ids.size()));

        assertThat(phraseService.getPhraseOfTheDay(meId, TODAY).id())
                .isEqualTo(phraseService.getPhraseOfTheDay(meId, TODAY).id())
                .isEqualTo(expected);
        Long tomorrow = ids.get((int) Math.floorMod(TODAY.plusDays(1).toEpochDay(), (long) ids.size()));
        assertThat(phraseService.getPhraseOfTheDay(meId, TODAY.plusDays(1)).id()).isEqualTo(tomorrow).isNotEqualTo(expected);

        mockMvc.perform(get("/api/home/phrase-of-the-day").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(expected))
                .andExpect(jsonPath("$.data.japanese").isNotEmpty())
                .andExpect(jsonPath("$.data.categoryLabel").isNotEmpty())
                .andExpect(jsonPath("$.data.favorite").value(false));
        mockMvc.perform(put("/api/phrases/{id}/favorite", expected).with(me)).andExpect(status().isOk());
        mockMvc.perform(get("/api/home/phrase-of-the-day").with(me))
                .andExpect(jsonPath("$.data.id").value(expected))
                .andExpect(jsonPath("$.data.favorite").value(true));
    }

    // ---------- popular posts ----------

    @Test
    @DisplayName("인기글: 최근 14일 ACTIVE 글을 (좋아요×2 + 댓글) 순, 같으면 최신순으로 3개")
    void popularPosts() throws Exception {
        ageAllExistingPosts();
        long a = savePost("A 댓글3", 0, 3, TODAY.minusDays(2), false);      // 점수 3
        long b = savePost("B 좋아요2", 2, 0, TODAY.minusDays(5), false);    // 점수 4
        long e = savePost("E 댓글4", 0, 4, TODAY.minusDays(1), false);      // 점수 4, B보다 최신
        savePost("C 오래됨", 9, 9, TODAY.minusDays(15), false);             // 14일 밖
        savePost("D 숨김", 9, 9, TODAY.minusDays(1), true);                 // ACTIVE 아님
        savePost("F 점수0", 0, 0, TODAY.minusDays(1), false);               // 4위

        mockMvc.perform(get("/api/home/popular-posts").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains((int) e, (int) b, (int) a)))
                .andExpect(jsonPath("$.data[0].title").value("E 댓글4"))
                .andExpect(jsonPath("$.data[0].categoryLabel").value("자유"))
                .andExpect(jsonPath("$.data[0].likeCount").value(0))
                .andExpect(jsonPath("$.data[0].commentCount").value(4))
                .andExpect(jsonPath("$.data[0].content").doesNotExist());
    }

    @Test
    @DisplayName("인기글: 최근 14일 글이 모자라면 최신 ACTIVE 글로 채운다 (중복 없이)")
    void popularPostsFilledWithLatest() throws Exception {
        ageAllExistingPosts();
        long recent = savePost("최근 글", 0, 1, TODAY.minusDays(3), false);
        long old1 = savePost("오래된 글 1", 5, 5, TODAY.minusDays(20), false);
        long old2 = savePost("오래된 글 2", 5, 5, TODAY.minusDays(30), false);
        savePost("오래된 글 3", 5, 5, TODAY.minusDays(40), false);
        savePost("숨김 글", 0, 0, TODAY.minusDays(19), true);

        mockMvc.perform(get("/api/home/popular-posts").with(me))
                .andExpect(jsonPath("$.data[*].id", contains((int) recent, (int) old1, (int) old2)));
    }

    // ---------- news / exchange (샘플 모드) ----------

    @Test
    @DisplayName("뉴스·환율: 키가 없거나 비활성이면 외부 호출 없이 sample=true 샘플")
    void newsAndExchangeSamples() throws Exception {
        mockMvc.perform(get("/api/home/news").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sample").value(true))
                .andExpect(jsonPath("$.data.items", hasSize(4)))
                .andExpect(jsonPath("$.data.items[0].title", startsWith("[샘플]")))
                .andExpect(jsonPath("$.data.items[0].link", startsWith("https://example.com/")))
                .andExpect(jsonPath("$.data.items[0].description").doesNotExist())
                .andExpect(jsonPath("$.data.updatedAt").isNotEmpty());
        mockMvc.perform(get("/api/home/exchange-rate").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currency").value("JPY"))
                .andExpect(jsonPath("$.data.unit").value(100))
                .andExpect(jsonPath("$.data.krw").value(900.00))
                .andExpect(jsonPath("$.data.baseDate").value("2027-01-01"))
                .andExpect(jsonPath("$.data.source").value("한국수출입은행"))
                .andExpect(jsonPath("$.data.sample").value(true));
    }

    @Test
    @DisplayName("설정 바인딩: application.yml의 키워드·TTL·타임아웃 (키는 환경변수 없으면 빈 값)")
    void propertiesBinding() {
        assertThat(homeProperties.news().keywords()).containsExactly("일본 비자", "워킹홀리데이 일본", "일본 입국", "엔화 환율");
        assertThat(homeProperties.news().cacheTtl()).isEqualTo(java.time.Duration.ofMinutes(30));
        assertThat(homeProperties.news().timeout()).isEqualTo(java.time.Duration.ofSeconds(4));
        assertThat(homeProperties.exchange().cacheTtl()).isEqualTo(java.time.Duration.ofHours(6));
        assertThat(homeProperties.exchange().baseUrl()).isEqualTo("https://oapi.koreaexim.go.kr");
        assertThat(homeProperties.news().live()).isFalse();
        assertThat(homeProperties.exchange().live()).isFalse();
    }

    @Test
    @DisplayName("로그인하지 않으면 401")
    void requiresLogin() throws Exception {
        mockMvc.perform(get("/api/home/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/home/news")).andExpect(status().isUnauthorized());
    }

    // ---------- helpers ----------

    /**
     * 출국일(DEPARTURE) 기준 할 일 7개. 출국일 2027-01-11, 오늘 2027-01-01이면
     * 서류 준비 -30 → 12/12(지남), 지난 일 -15 → 12/27(완료 처리), 오늘 마감 -10 → 1/1, 5일 남음 -5 → 1/6,
     * 7일 남음 -3 → 1/8, 8일 남음 -2 → 1/9, 기한 없음.
     */
    private VisaType createVisaType() {
        Country japan = countryRepository.findByCode("JP").orElseThrow();
        VisaType visaType = visaTypeRepository.save(VisaType.create(japan, "HOME_TEST", "홈 테스트 비자", null, 98));
        Stage stage = stageRepository.save(Stage.create(visaType, "준비", 1));
        TaskTemplate docs = taskTemplateRepository.save(
                TaskTemplate.create(visaType, stage, "서류 준비", null, BaseDateType.DEPARTURE, -30, 1));
        documentTemplateRepository.save(DocumentTemplate.create(docs, "여권", null, null, null, ApplicantCondition.ALL, true, 1));
        documentTemplateRepository.save(DocumentTemplate.create(docs, "사진", null, null, null, ApplicantCondition.ALL, true, 2));
        TaskTemplate fiveDays = taskTemplateRepository.save(
                TaskTemplate.create(visaType, stage, "5일 남음", null, BaseDateType.DEPARTURE, -5, 4));
        documentTemplateRepository.save(DocumentTemplate.create(fiveDays, "잔고증명", null, null, null, ApplicantCondition.ALL, true, 1));
        taskTemplateRepository.save(TaskTemplate.create(visaType, stage, "지난 일 (완료)", null, BaseDateType.DEPARTURE, -15, 2));
        taskTemplateRepository.save(TaskTemplate.create(visaType, stage, "오늘 마감", null, BaseDateType.DEPARTURE, -10, 3));
        taskTemplateRepository.save(TaskTemplate.create(visaType, stage, "7일 남음", null, BaseDateType.DEPARTURE, -3, 5));
        taskTemplateRepository.save(TaskTemplate.create(visaType, stage, "8일 남음", null, BaseDateType.DEPARTURE, -2, 6));
        taskTemplateRepository.save(TaskTemplate.create(visaType, stage, "기한 없음", null, null, null, 7));
        return visaType;
    }

    private long registerVisa(Long visaTypeId, String departureDate) throws Exception {
        String baseDates = departureDate == null ? "null" : "{\"departureDate\": \"" + departureDate + "\"}";
        String response = mockMvc.perform(post("/api/user-visas").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visaTypeId\": " + visaTypeId + ", \"baseDates\": " + baseDates + "}"))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private static UserTask byTitle(List<UserTask> tasks, String title) {
        return tasks.stream().filter(t -> t.getTaskTemplate().getTitle().equals(title)).findFirst().orElseThrow();
    }

    /** 샘플 데이터 등 기존 글이 결과에 끼지 않게 오래된 글로 만든다 (트랜잭션 롤백으로 원복) */
    private void ageAllExistingPosts() {
        entityManager.createNativeQuery("update post set created_at = :old")
                .setParameter("old", LocalDateTime.of(2000, 1, 1, 0, 0))
                .executeUpdate();
    }

    private long savePost(String title, int likes, int comments, LocalDate createdDate, boolean hidden) {
        Post post = Post.create(userService.getUserEntity(meId), PostCategory.FREE, title, "본문");
        if (hidden) {
            post.hide();
        }
        postRepository.saveAndFlush(post);
        entityManager.createNativeQuery(
                        "update post set like_count = :likes, comment_count = :comments, created_at = :createdAt where id = :id")
                .setParameter("likes", likes)
                .setParameter("comments", comments)
                .setParameter("createdAt", createdDate.atTime(12, 0))
                .setParameter("id", post.getId())
                .executeUpdate();
        entityManager.clear();
        return post.getId();
    }
}
