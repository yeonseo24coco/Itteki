package com.visamate.admin;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.AiCallLog;
import com.visamate.ai.repository.AiCallLogRepository;
import com.visamate.community.dto.CommentCreateRequest;
import com.visamate.community.dto.PostWriteRequest;
import com.visamate.community.dto.ReportCreateRequest;
import com.visamate.community.dto.ReportResolveRequest;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.entity.ReportReason;
import com.visamate.community.entity.ReportTargetType;
import com.visamate.community.service.CommentService;
import com.visamate.community.service.PostService;
import com.visamate.community.service.ReportAdminService;
import com.visamate.community.service.ReportService;
import com.visamate.community.service.Viewer;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import com.visamate.visa.dto.BaseDatesRequest;
import com.visamate.visa.dto.UserVisaCreateRequest;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.VisaTypeRepository;
import com.visamate.visa.service.UserVisaService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 관리자 대시보드: 회원·비자·신고·AI 집계. 오늘 = 2027-03-10 (Asia/Seoul) 고정.
 * 다른 데이터(샘플 등)와 섞여도 맞도록, 데이터를 만들기 전후 응답의 차이로 검증한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AdminDashboardApiTest.FixedClockConfig.class)
class AdminDashboardApiTest {

    static final LocalDate TODAY = LocalDate.of(2027, 3, 10);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            // UTC 03:00 = 서울 12:00 (클록 zone과 무관하게 서울 날짜로 계산하는지 보려고 UTC zone)
            return Clock.fixed(Instant.parse("2027-03-10T03:00:00Z"), ZoneId.of("UTC"));
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired UserVisaService userVisaService;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired PostService postService;
    @Autowired CommentService commentService;
    @Autowired ReportService reportService;
    @Autowired ReportAdminService reportAdminService;
    @Autowired AiCallLogRepository aiCallLogRepository;
    @Autowired EntityManager entityManager;

    @Test
    @DisplayName("관리자는 회원·비자·신고·AI 집계를 받는다")
    void dashboard() throws Exception {
        long admin = signup("admin@example.com");
        userService.grantAdmin(admin);
        RequestPostProcessor adminLogin = user((LoginUser) userDetailsService.loadUserByUsername("admin@example.com"));
        DocumentContext before = dashboard(adminLogin);

        // 회원: a·d는 오늘(서울) 가입, b는 어제 마지막 순간, c는 내일 0시. d는 탈퇴
        long a = signup("a@example.com");
        long b = signup("b@example.com");
        long c = signup("c@example.com");
        long d = signup("d@example.com");
        setCreatedAt(a, "2027-03-10 00:00:00");
        setCreatedAt(b, "2027-03-09 23:59:59");
        setCreatedAt(c, "2027-03-11 00:00:00");
        setCreatedAt(d, "2027-03-10 23:59:59");
        entityManager.createNativeQuery("update users set withdrawn_at = '2027-03-10 10:00:00' where id = :id")
                .setParameter("id", d).executeUpdate();

        // 비자: 워홀 2, 유학 1
        VisaType wh = visaTypeRepository.findByCode("JP_WORKING_HOLIDAY").orElseThrow();
        VisaType student = visaTypeRepository.findByCode("JP_STUDENT").orElseThrow();
        registerVisa(a, wh);
        registerVisa(b, wh);
        registerVisa(c, student);

        // 신고: post1 3명 → 자동 숨김(대기), post2 1명(대기), comment 3명 → 자동 숨김(대기),
        //       post3 3명 → 자동 숨김 후 관리자 HIDE(ACCEPTED라 둘 다 빠짐)
        Viewer writer = new Viewer(a, false);
        long post1 = postService.create(writer, new PostWriteRequest(PostCategory.FREE, "글1", "본문")).id();
        long post2 = postService.create(writer, new PostWriteRequest(PostCategory.FREE, "글2", "본문")).id();
        long post3 = postService.create(writer, new PostWriteRequest(PostCategory.FREE, "글3", "본문")).id();
        long comment = commentService.create(writer, post2, new CommentCreateRequest("댓글", null)).id();
        List<Long> reporters = List.of(signup("r1@example.com"), signup("r2@example.com"), signup("r3@example.com"));
        for (Long reporter : reporters) {
            report(reporter, ReportTargetType.POST, post1);
            report(reporter, ReportTargetType.COMMENT, comment);
            report(reporter, ReportTargetType.POST, post3);
        }
        report(reporters.get(0), ReportTargetType.POST, post2);
        reportAdminService.resolve(new ReportResolveRequest(ReportTargetType.POST, post3,
                ReportResolveRequest.Action.HIDE));

        // AI: 사용자 호출 1(성공, 유료 모델) + 시스템 호출 1(실패, fake)
        AiCallLog userCall = AiCallLog.reserve(userService.getUserEntity(a), AgentType.VISA_QNA,
                "claude-haiku-5-5", TODAY);
        userCall.finish(true, 1, 100, 1000, 200, 300, 400, null);
        AiCallLog systemCall = AiCallLog.reserve(null, AgentType.MODERATION, "fake", TODAY);
        systemCall.finish(false, 1, 100, 10, 0, 0, 0, "ERR");
        aiCallLogRepository.save(userCall);
        aiCallLogRepository.save(systemCall);
        aiCallLogRepository.save(AiCallLog.reserve(null, AgentType.MODERATION, "fake", TODAY.minusDays(1)));
        entityManager.flush();

        // r1~r3은 생성 시각이 실제 시각이라 오늘 가입 집계에서 빠지도록 과거로 옮긴다
        for (Long reporter : reporters) {
            setCreatedAt(reporter, "2027-03-01 12:00:00");
        }
        DocumentContext after = dashboard(adminLogin);

        assertThat(delta(before, after, "$.data.users.total")).isEqualTo(6);       // a, b, c, r1~r3
        assertThat(delta(before, after, "$.data.users.todaySignups")).isEqualTo(2); // a, d
        assertThat(delta(before, after, "$.data.users.withdrawn")).isEqualTo(1);    // d

        assertThat(delta(before, after, "$.data.visas.total")).isEqualTo(3);
        Map<String, Long> typeDelta = typeCounts(after);
        typeCounts(before).forEach((name, count) -> typeDelta.merge(name, -count, Long::sum));
        assertThat(typeDelta.get(wh.getName())).isEqualTo(2);
        assertThat(typeDelta.get(student.getName())).isEqualTo(1);
        List<Number> counts = after.read("$.data.visas.byType[*].count");
        assertThat(counts).isSortedAccordingTo((x, y) -> Long.compare(y.longValue(), x.longValue()));

        assertThat(delta(before, after, "$.data.reports.pendingTargets")).isEqualTo(3);    // post1, post2, comment
        assertThat(delta(before, after, "$.data.reports.autoHiddenTargets")).isEqualTo(2); // post1, comment

        assertThat((String) after.read("$.data.ai.date")).isEqualTo("2027-03-10");
        assertThat(delta(before, after, "$.data.ai.calls")).isEqualTo(2);
        assertThat(delta(before, after, "$.data.ai.successCalls")).isEqualTo(1);
        assertThat(delta(before, after, "$.data.ai.systemCalls")).isEqualTo(1);
        assertThat(delta(before, after, "$.data.ai.inputTokens")).isEqualTo(1010);
        assertThat(delta(before, after, "$.data.ai.outputTokens")).isEqualTo(200);
        assertThat(delta(before, after, "$.data.ai.cacheReadTokens")).isEqualTo(300);
        assertThat(delta(before, after, "$.data.ai.cacheCreationTokens")).isEqualTo(400);
        Object cost = after.read("$.data.ai.estimatedCostUsd");
        assertThat(cost).isInstanceOf(Number.class);
        assertThat(((Number) cost).doubleValue()).isPositive();
        List<String> agents = after.read("$.data.ai.byAgent[*].agentType");
        assertThat(agents).contains("VISA_QNA", "MODERATION");
        assertThat((String) after.read("$.data.generatedAt")).startsWith("2027-03-10T12:00");
    }

    @Test
    @DisplayName("일반 사용자는 403")
    void forbiddenForUser() throws Exception {
        signup("user@example.com");
        mockMvc.perform(get("/api/admin/dashboard")
                        .with(user((LoginUser) userDetailsService.loadUserByUsername("user@example.com"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    private DocumentContext dashboard(RequestPostProcessor admin) throws Exception {
        String body = mockMvc.perform(get("/api/admin/dashboard").with(admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.parse(body);
    }

    private static long delta(DocumentContext before, DocumentContext after, String path) {
        return ((Number) after.read(path)).longValue() - ((Number) before.read(path)).longValue();
    }

    private static Map<String, Long> typeCounts(DocumentContext json) {
        List<Map<String, Object>> byType = json.read("$.data.visas.byType");
        Map<String, Long> result = new HashMap<>();
        byType.forEach(t -> result.put((String) t.get("name"), ((Number) t.get("count")).longValue()));
        return result;
    }

    private long signup(String email) {
        return userService.signup(new SignupRequest(email, "password123", "tester")).id();
    }

    private void setCreatedAt(long userId, String dateTime) {
        entityManager.flush();
        entityManager.createNativeQuery("update users set created_at = cast(:at as timestamp) where id = :id")
                .setParameter("at", dateTime).setParameter("id", userId).executeUpdate();
    }

    private void registerVisa(long userId, VisaType type) {
        userVisaService.register(userId, new UserVisaCreateRequest(type.getId(),
                new BaseDatesRequest(LocalDate.of(2027, 6, 1), LocalDate.of(2027, 6, 1), null, null, null)));
    }

    private void report(long reporter, ReportTargetType type, long targetId) {
        reportService.create(new Viewer(reporter, false),
                new ReportCreateRequest(type, targetId, ReportReason.SPAM, null));
    }
}
