package com.visamate.notification;

import com.jayway.jsonpath.JsonPath;
import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.notification.service.NotificationGenerator;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.user.dto.SignupRequest;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 인앱 알림: 생성 규칙(D-7·D-1·지남·서류 만료 7일 전), 중복 방지, 이벤트로 정리·재생성, 알림함 API.
 *
 * 오늘 = 2027-01-01 (Asia/Seoul) 고정. 출국일 2027-03-01 기준으로 할 일 마감일:
 * "7일 전" 01-08, "내일" 01-02, "지남" 2026-12-31, "먼 일" 02-01 (알림 없음).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(NotificationApiTest.FixedClockConfig.class)
class NotificationApiTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 1);
    private static final LocalDate DEPARTURE = LocalDate.of(2027, 3, 1);
    private static final String IN_7 = "7일 뒤 할 일";
    private static final String TOMORROW = "내일 할 일";
    private static final String OVERDUE = "어제 할 일";
    private static final String FAR = "먼 할 일";
    private static final String BALANCE = "잔고증명서";
    private static final String PERMIT = "국외여행허가서";

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired EntityManager em;
    @Autowired NotificationGenerator generator;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired CountryRepository countryRepository;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired StageRepository stageRepository;
    @Autowired TaskTemplateRepository taskTemplateRepository;
    @Autowired DocumentTemplateRepository documentTemplateRepository;

    VisaType testVisa;
    RequestPostProcessor me;
    RequestPostProcessor other;

    @BeforeEach
    void setUp() {
        Country japan = countryRepository.findByCode("JP").orElseThrow();
        testVisa = visaTypeRepository.save(VisaType.create(japan, "TEST_NOTI_VISA", "알림 테스트 비자", null, 97));
        Stage stage = stageRepository.save(Stage.create(testVisa, "준비", 1));
        task(stage, IN_7, TODAY.plusDays(7), 1);
        task(stage, TOMORROW, TODAY.plusDays(1), 2);
        task(stage, OVERDUE, TODAY.minusDays(1), 3);
        TaskTemplate far = task(stage, FAR, LocalDate.of(2027, 2, 1), 4);
        documentTemplateRepository.save(DocumentTemplate.create(far, BALANCE, null, "은행", 30,
                ApplicantCondition.ALL, true, 1));
        documentTemplateRepository.save(DocumentTemplate.create(far, PERMIT, null, "병무청", 30,
                ApplicantCondition.MILITARY_NOT_COMPLETED, true, 2));

        me = login("noti-me@example.com");
        other = login("noti-other@example.com");
    }

    // ---- 생성 ----

    @Test
    @DisplayName("비자 등록 직후 D-7·내일·지남 알림이 바로 생기고, 문구·링크가 채워진다")
    void registrationGeneratesImmediately() throws Exception {
        long visaId = register(me);
        Map<String, Long> tasks = taskIds(me, visaId);

        String body = list(me, 0, 20)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.unreadCount").value(3))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andReturn().getResponse().getContentAsString();

        Map<String, Object> d7 = item(body, "DUE_IN_7_DAYS");
        assertThat(d7.get("title")).isEqualTo("마감 7일 전 · " + IN_7);
        assertThat(d7.get("message")).isEqualTo("2027-01-08까지 해야 해요 (일본 알림 테스트 비자)");
        assertThat(d7.get("read")).isEqualTo(false);
        assertThat(((Number) d7.get("userVisaId")).longValue()).isEqualTo(visaId);
        assertThat(((Number) d7.get("taskId")).longValue()).isEqualTo(tasks.get(IN_7));
        assertThat(d7.get("documentId")).isNull();
        assertThat(d7.get("createdAt")).isNotNull();

        Map<String, Object> d1 = item(body, "DUE_TOMORROW");
        assertThat(d1.get("title")).isEqualTo("내일 마감 · " + TOMORROW);
        assertThat(d1.get("message")).isEqualTo("2027-01-02까지 해야 해요 (일본 알림 테스트 비자)");
        assertThat(((Number) d1.get("taskId")).longValue()).isEqualTo(tasks.get(TOMORROW));

        Map<String, Object> overdue = item(body, "OVERDUE");
        assertThat(overdue.get("title")).isEqualTo("마감 지남 · " + OVERDUE);
        assertThat(overdue.get("message")).isEqualTo("2026-12-31 마감이 지났어요. 완료했다면 체크해 주세요");
        assertThat(((Number) overdue.get("taskId")).longValue()).isEqualTo(tasks.get(OVERDUE));

        // 다른 사용자에게는 없다
        list(other, 0, 20).andExpect(jsonPath("$.data.items.length()").value(0))
                .andExpect(jsonPath("$.data.unreadCount").value(0));
    }

    @Test
    @DisplayName("생성기를 여러 번 실행해도 중복이 없다")
    void generatorIsIdempotent() throws Exception {
        register(me);
        assertThat(generator.generateAll()).isZero();
        assertThat(generator.generateAll()).isZero();
        unreadCount(me).andExpect(jsonPath("$.data.count").value(3));
    }

    @Test
    @DisplayName("완료·건너뛴 할 일은 생성 대상에서 빠지고, 안 읽은 마감 알림은 지워지며 읽은 건 남는다. 다시 열면 재생성")
    void closingTaskCleansUnread() throws Exception {
        long visaId = register(me);
        Map<String, Long> tasks = taskIds(me, visaId);
        long d7Id = notificationId(me, "DUE_IN_7_DAYS");

        read(me, d7Id).andExpect(status().isOk());
        changeTaskStatus(me, tasks.get(IN_7), "DONE");       // 읽은 알림 → 남음
        changeTaskStatus(me, tasks.get(TOMORROW), "SKIPPED"); // 안 읽은 알림 → 삭제
        changeTaskStatus(me, tasks.get(OVERDUE), "DONE");     // 안 읽은 알림 → 삭제

        String body = list(me, 0, 20)
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(d7Id))
                .andExpect(jsonPath("$.data.items[0].read").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(0))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).isNotNull();

        // 끝난 할 일은 다시 돌려도 생성하지 않는다
        assertThat(generator.generateAll()).isZero();

        // 다시 열면 그 비자의 오늘 분이 바로 다시 생긴다
        changeTaskStatus(me, tasks.get(TOMORROW), "TODO");
        list(me, 0, 20)
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[?(@.type == 'DUE_TOMORROW')].read").value(false));
    }

    @Test
    @DisplayName("기준일 변경: 옛 날짜의 안 읽은 알림은 지우고(읽은 건 유지) 새 날짜로 바로 다시 만든다")
    void baseDateChangeRegenerates() throws Exception {
        long visaId = register(me);
        Map<String, Long> tasks = taskIds(me, visaId);
        long d7Id = notificationId(me, "DUE_IN_7_DAYS");
        read(me, d7Id).andExpect(status().isOk());

        // 출국 +6일 → 마감: 7일 뒤 할 일 01-14, 내일 할 일 01-08(D-7), 어제 할 일 01-06
        mockMvc.perform(put("/api/user-visas/{id}/base-dates", visaId).with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departureDate\": \"" + DEPARTURE.plusDays(6) + "\"}"))
                .andExpect(status().isOk());

        String body = list(me, 0, 20)
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.unreadCount").value(1))
                .andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> items = JsonPath.read(body, "$.data.items");
        Map<String, Object> fresh = items.stream().filter(i -> i.get("read").equals(false)).findFirst().orElseThrow();
        assertThat(fresh.get("type")).isEqualTo("DUE_IN_7_DAYS");
        assertThat(((Number) fresh.get("taskId")).longValue()).isEqualTo(tasks.get(TOMORROW));
        assertThat(fresh.get("message")).isEqualTo("2027-01-08까지 해야 해요 (일본 알림 테스트 비자)");
        Map<String, Object> old = items.stream().filter(i -> i.get("read").equals(true)).findFirst().orElseThrow();
        assertThat(((Number) old.get("id")).longValue()).isEqualTo(d7Id);

        assertThat(generator.generateAll()).isZero();
    }

    @Test
    @DisplayName("서류: READY·발급일로 만료가 7일 뒤면 바로 생성, 하루라도 다르거나 SUBMITTED면 생성 안 함, 상태 바꾸면 안 읽은 건 정리")
    void documentExpiring() throws Exception {
        long visaId = register(me);
        long balanceId = documentId(me, visaId, BALANCE);

        // 만료 2027-01-09 (8일 뒤) → 없음
        patchDocument(me, balanceId, "{\"status\": \"READY\", \"issuedDate\": \"2026-12-10\"}");
        unreadCount(me).andExpect(jsonPath("$.data.count").value(3));

        // 만료 2027-01-08 (7일 뒤) → 즉시 생성
        patchDocument(me, balanceId, "{\"status\": \"READY\", \"issuedDate\": \"2026-12-09\"}");
        String body = list(me, 0, 20).andExpect(jsonPath("$.data.unreadCount").value(4))
                .andReturn().getResponse().getContentAsString();
        Map<String, Object> doc = item(body, "DOCUMENT_EXPIRING");
        assertThat(doc.get("title")).isEqualTo("유효기간 임박 · " + BALANCE);
        assertThat(doc.get("message")).isEqualTo("2027-01-08에 만료돼요. 제출 전이라면 다시 발급이 필요할 수 있어요");
        assertThat(((Number) doc.get("documentId")).longValue()).isEqualTo(balanceId);
        assertThat(((Number) doc.get("userVisaId")).longValue()).isEqualTo(visaId);
        assertThat(doc.get("taskId")).isNotNull();
        assertThat(generator.generateAll()).isZero();

        // 제출 완료 → 안 읽은 알림 정리, 다시 생성 안 함
        patchDocument(me, balanceId, "{\"status\": \"SUBMITTED\", \"issuedDate\": \"2026-12-09\"}");
        unreadCount(me).andExpect(jsonPath("$.data.count").value(3));
        assertThat(generator.generateAll()).isZero();
        unreadCount(me).andExpect(jsonPath("$.data.count").value(3));
    }

    @Test
    @DisplayName("프로필 변경으로 서류가 삭제돼도 오류 없이 읽은 알림은 남고 documentId만 null이 된다")
    void documentDeletedByProfileChange() throws Exception {
        long visaId = register(me);
        long permitId = documentId(me, visaId, PERMIT);

        patchDocument(me, permitId, "{\"status\": \"READY\", \"issuedDate\": \"2026-12-09\"}");
        long docNotificationId = notificationId(me, "DOCUMENT_EXPIRING");
        read(me, docNotificationId).andExpect(status().isOk());

        // 미준비로 되돌리면 손대지 않은 서류가 되어 프로필 변경 시 삭제 대상
        patchDocument(me, permitId, "{\"status\": \"NOT_READY\"}");
        mockMvc.perform(put("/api/users/me/profile").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"militaryStatus\": \"COMPLETED\"}"))
                .andExpect(status().isOk());
        em.flush();
        em.clear();

        List<String> names = JsonPath.read(timeline(me, visaId), "$.data.stages[0].tasks[3].documents[*].name");
        assertThat(names).containsExactly(BALANCE);
        String body = list(me, 0, 20).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> docs = JsonPath.read(body, "$.data.items[?(@.id == " + docNotificationId + ")]");
        assertThat(docs).hasSize(1);
        assertThat(docs.get(0).get("documentId")).isNull();
        assertThat(docs.get(0).get("taskId")).isNotNull();
        assertThat(docs.get(0).get("read")).isEqualTo(true);
    }

    // ---- API ----

    @Test
    @DisplayName("목록 페이징(최신순)·안 읽은 수·읽음(두 번 해도 그대로)·모두 읽음")
    void listAndRead() throws Exception {
        register(me);

        list(me, 0, 2)
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(3));
        String page1 = list(me, 1, 2)
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andReturn().getResponse().getContentAsString();
        // 최신순: 같은 시각에 만들어졌으면 id 큰 것이 먼저 → 마지막 페이지에 가장 작은 id
        List<Number> allIds = JsonPath.read(list(me, 0, 20).andReturn().getResponse().getContentAsString(),
                "$.data.items[*].id");
        assertThat(allIds).extracting(Number::longValue).isSortedAccordingTo((a, b) -> Long.compare(b, a));
        assertThat(((Number) JsonPath.read(page1, "$.data.items[0].id")).longValue())
                .isEqualTo(allIds.get(2).longValue());

        long id = allIds.get(0).longValue();
        read(me, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.read").value(true));
        read(me, id).andExpect(status().isOk()).andExpect(jsonPath("$.data.read").value(true));
        unreadCount(me).andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(2));

        mockMvc.perform(patch("/api/notifications/read-all").with(me).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(2));
        unreadCount(me).andExpect(jsonPath("$.data.count").value(0));
        mockMvc.perform(patch("/api/notifications/read-all").with(me).with(csrf()))
                .andExpect(jsonPath("$.data.updated").value(0));
    }

    @Test
    @DisplayName("남의 알림·없는 알림 읽음은 404, 미로그인 401, 남의 모두 읽음은 내 것에 영향 없음")
    void readErrors() throws Exception {
        register(me);
        long id = notificationId(me, "OVERDUE");

        read(other, id)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOTIFICATION_NOT_FOUND"));
        read(me, 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOTIFICATION_NOT_FOUND"));
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications/unread-count")).andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/notifications/read-all").with(other).with(csrf()))
                .andExpect(jsonPath("$.data.updated").value(0));
        unreadCount(me).andExpect(jsonPath("$.data.count").value(3));
        list(me, 0, 20).andExpect(jsonPath("$.data.items[0].documentId").value(nullValue()));
    }

    // ---- helpers ----

    private TaskTemplate task(Stage stage, String title, LocalDate due, int sortOrder) {
        int offset = (int) ChronoUnit.DAYS.between(DEPARTURE, due);
        return taskTemplateRepository.save(
                TaskTemplate.create(testVisa, stage, title, null, BaseDateType.DEPARTURE, offset, sortOrder));
    }

    private ResultActions list(RequestPostProcessor who, int page, int size) throws Exception {
        return mockMvc.perform(get("/api/notifications").with(who)
                .param("page", String.valueOf(page)).param("size", String.valueOf(size)));
    }

    private ResultActions unreadCount(RequestPostProcessor who) throws Exception {
        return mockMvc.perform(get("/api/notifications/unread-count").with(who));
    }

    private ResultActions read(RequestPostProcessor who, long id) throws Exception {
        return mockMvc.perform(patch("/api/notifications/{id}/read", id).with(who).with(csrf()));
    }

    private Map<String, Object> item(String listBody, String type) {
        List<Map<String, Object>> found = JsonPath.read(listBody, "$.data.items[?(@.type == '" + type + "')]");
        assertThat(found).hasSize(1);
        return found.get(0);
    }

    private long notificationId(RequestPostProcessor who, String type) throws Exception {
        String body = list(who, 0, 50).andReturn().getResponse().getContentAsString();
        return ((Number) item(body, type).get("id")).longValue();
    }

    private void changeTaskStatus(RequestPostProcessor who, long taskId, String status) throws Exception {
        mockMvc.perform(patch("/api/tasks/{id}/status", taskId).with(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    private void patchDocument(RequestPostProcessor who, long id, String body) throws Exception {
        mockMvc.perform(patch("/api/documents/{id}", id).with(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    private long register(RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/user-visas").with(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"visaTypeId": %d, "baseDates": {"departureDate": "%s"}}
                                """.formatted(testVisa.getId(), DEPARTURE)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.data.id")).longValue();
    }

    private String timeline(RequestPostProcessor who, long visaId) throws Exception {
        return mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(visaId)).with(who))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private Map<String, Long> taskIds(RequestPostProcessor who, long visaId) throws Exception {
        List<Map<String, Object>> tasks = JsonPath.read(timeline(who, visaId), "$.data.stages[0].tasks");
        return tasks.stream().collect(java.util.stream.Collectors.toMap(
                t -> (String) t.get("title"), t -> ((Number) t.get("id")).longValue()));
    }

    private long documentId(RequestPostProcessor who, long visaId, String name) throws Exception {
        List<Number> ids = JsonPath.read(timeline(who, visaId),
                "$.data.stages[0].tasks[3].documents[?(@.name == '" + name + "')].id");
        return ids.get(0).longValue();
    }

    private RequestPostProcessor login(String email) {
        userService.signup(new SignupRequest(email, "password123", "tester"));
        return user((LoginUser) userDetailsService.loadUserByUsername(email));
    }
}
