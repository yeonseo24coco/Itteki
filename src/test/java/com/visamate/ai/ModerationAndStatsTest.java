package com.visamate.ai;

import com.visamate.ai.client.FakeLlmClient;
import com.visamate.ai.client.LlmRequest;
import com.visamate.ai.dto.AiDailyStats;
import com.visamate.ai.entity.AgentType;
import com.visamate.ai.entity.AiCallLog;
import com.visamate.ai.repository.AiCallLogRepository;
import com.visamate.ai.service.AiStatsService;
import com.visamate.ai.service.ModerationService;
import com.visamate.community.entity.Comment;
import com.visamate.community.entity.Post;
import com.visamate.community.entity.PostCategory;
import com.visamate.community.entity.PostStatus;
import com.visamate.community.entity.Report;
import com.visamate.community.entity.ReportReason;
import com.visamate.community.entity.ReportStatus;
import com.visamate.community.entity.ReportTargetType;
import com.visamate.community.repository.CommentRepository;
import com.visamate.community.repository.PostRepository;
import com.visamate.community.repository.ReportRepository;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.entity.User;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ModerationAgent(신고 판별)와 관리자용 AI 통계 (fake 모드, 실제 API 호출 없음).
 * 테스트 트랜잭션은 커밋되지 않으므로 AFTER_COMMIT 리스너 대신 ModerationService를 직접 부른다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ModerationAndStatsTest {

    @Autowired MockMvc mockMvc;
    @Autowired FakeLlmClient fakeLlm;
    @Autowired ModerationService moderationService;
    @Autowired AiStatsService aiStatsService;
    @Autowired AiCallLogRepository aiCallLogRepository;
    @Autowired PostRepository postRepository;
    @Autowired CommentRepository commentRepository;
    @Autowired ReportRepository reportRepository;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired Clock clock;

    User author;
    User reporter1;
    User reporter2;
    Post spamPost;

    @BeforeEach
    void setUp() {
        fakeLlm.reset();
        author = signup("mod-author@example.com");
        reporter1 = signup("mod-r1@example.com");
        reporter2 = signup("mod-r2@example.com");
        spamPost = postRepository.save(Post.create(author, PostCategory.FREE, "부업 소개",
                "하루 10분 수익 보장! 오픈채팅으로 연락 주세요"));
    }

    // ---- ModerationAgent ----

    @Test
    @DisplayName("신고 → AI 요약 저장 (시스템 호출 로그: user 없음), 글·신고 상태는 그대로")
    void summarizesReport() {
        Report report = report(reporter1, ReportTargetType.POST, spamPost.getId(), ReportReason.SPAM, "광고예요");

        assertThat(moderationService.moderate(report.getId())).isEqualTo(ModerationService.Outcome.SUMMARIZED);

        Report saved = reportRepository.findById(report.getId()).orElseThrow();
        assertThat(saved.getAiSummary()).startsWith("[위반 가능성 높음] 스팸·광고 — ");
        assertThat(saved.getStatus()).isEqualTo(ReportStatus.PENDING);
        assertThat(postRepository.findById(spamPost.getId()).orElseThrow().getStatus()).isEqualTo(PostStatus.ACTIVE);

        LlmRequest request = fakeLlm.lastRequest();
        assertThat(request.agentType()).isEqualTo(AgentType.MODERATION);
        assertThat(request.maxTokens()).isEqualTo(300);
        assertThat(request.systemBlocks()).allMatch(LlmRequest.SystemBlock::cache);
        assertThat(request.userMessage()).contains("<content type=\"게시글\">").contains("제목: 부업 소개")
                .contains("<reasons>").contains("스팸·광고: 광고예요");
        assertThat(request.jsonSchema()).containsEntry("additionalProperties", false);

        List<AiCallLog> logs = aiCallLogRepository.findByUserIsNullAndAgentTypeOrderByIdAsc(AgentType.MODERATION);
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getUser()).isNull();
        assertThat(logs.get(0).isSuccess()).isTrue();
        assertThat(logs.get(0).getModel()).isEqualTo("fake");
        assertThat(logs.get(0).getUsageDate()).isEqualTo(LocalDate.now(clock));
    }

    @Test
    @DisplayName("같은 대상의 두 번째 신고는 LLM을 다시 부르지 않고 요약을 복사한다")
    void secondReportCopiesSummary() {
        Report first = report(reporter1, ReportTargetType.POST, spamPost.getId(), ReportReason.SPAM, null);
        moderationService.moderate(first.getId());
        Report second = report(reporter2, ReportTargetType.POST, spamPost.getId(), ReportReason.ABUSE, null);

        assertThat(moderationService.moderate(second.getId())).isEqualTo(ModerationService.Outcome.COPIED);

        assertThat(fakeLlm.callCount()).isEqualTo(1);
        assertThat(reportRepository.findById(second.getId()).orElseThrow().getAiSummary())
                .isEqualTo(reportRepository.findById(first.getId()).orElseThrow().getAiSummary());
        assertThat(aiCallLogRepository.findByUserIsNullAndAgentTypeOrderByIdAsc(AgentType.MODERATION)).hasSize(1);
    }

    @Test
    @DisplayName("댓글 신고도 판별한다 (금칙어 없음 → 위반 가능성 낮음)")
    void commentReport() {
        Comment comment = commentRepository.save(Comment.create(spamPost, author, "저도 궁금해요"));
        Report report = report(reporter1, ReportTargetType.COMMENT, comment.getId(), ReportReason.ETC, null);

        moderationService.moderate(report.getId());

        assertThat(reportRepository.findById(report.getId()).orElseThrow().getAiSummary())
                .startsWith("[위반 가능성 낮음] — ");
        assertThat(fakeLlm.lastRequest().userMessage()).contains("<content type=\"댓글\">").doesNotContain("제목:");
        assertThat(commentRepository.findById(comment.getId()).orElseThrow().isVisible()).isTrue();
    }

    @Test
    @DisplayName("시스템 일일 한도(200) 초과면 LLM 없이 건너뛰고 요약도 남기지 않는다")
    void systemLimitSkips() {
        LocalDate today = LocalDate.now(clock);
        for (int i = 0; i < 200; i++) {
            aiCallLogRepository.save(AiCallLog.reserve(null, AgentType.MODERATION, "fake", today));
        }
        Report report = report(reporter1, ReportTargetType.POST, spamPost.getId(), ReportReason.SPAM, null);

        assertThat(moderationService.moderate(report.getId())).isEqualTo(ModerationService.Outcome.SKIPPED_LIMIT);

        assertThat(fakeLlm.callCount()).isZero();
        assertThat(reportRepository.findById(report.getId()).orElseThrow().getAiSummary()).isNull();
        assertThat(aiCallLogRepository.findByUserIsNullAndAgentTypeOrderByIdAsc(AgentType.MODERATION)).hasSize(200);
    }

    @Test
    @DisplayName("사용자 한도를 다 쓴 사용자가 신고해도 시스템 판별은 된다 (한도가 서로 분리)")
    void userLimitDoesNotAffectSystem() {
        for (int i = 0; i < 20; i++) {
            aiCallLogRepository.save(AiCallLog.reserve(reporter1, AgentType.PHRASE, "fake", LocalDate.now(clock)));
        }
        Report report = report(reporter1, ReportTargetType.POST, spamPost.getId(), ReportReason.SPAM, null);

        assertThat(moderationService.moderate(report.getId())).isEqualTo(ModerationService.Outcome.SUMMARIZED);
    }

    @Test
    @DisplayName("refusal이면 '판별 불가' 요약, 잘못된 응답 2번이면 요약 없이 FAILED — 둘 다 상태 불변")
    void refusalAndInvalid() {
        fakeLlm.enqueue(FakeLlmClient.refusal());
        Report refused = report(reporter1, ReportTargetType.POST, spamPost.getId(), ReportReason.SPAM, null);
        moderationService.moderate(refused.getId());
        assertThat(reportRepository.findById(refused.getId()).orElseThrow().getAiSummary()).startsWith("[판별 불가]");

        Post other = postRepository.save(Post.create(author, PostCategory.FREE, "제목", "본문"));
        fakeLlm.enqueue(FakeLlmClient.raw("not json"), FakeLlmClient.raw("{\"verdict\":\"MAYBE\"}"));
        Report invalid = report(reporter1, ReportTargetType.POST, other.getId(), ReportReason.ETC, null);
        assertThat(moderationService.moderate(invalid.getId())).isEqualTo(ModerationService.Outcome.FAILED);
        assertThat(reportRepository.findById(invalid.getId()).orElseThrow().getAiSummary()).isNull();
        assertThat(postRepository.findById(other.getId()).orElseThrow().getStatus()).isEqualTo(PostStatus.ACTIVE);
    }

    @Test
    @DisplayName("신고 API는 LLM을 기다리지 않는다 (판별은 커밋 후 비동기 — 롤백되는 테스트 트랜잭션에선 실행 안 됨)")
    void reportApiDoesNotCallLlmSynchronously() throws Exception {
        LoginUser login = (LoginUser) userDetailsService.loadUserByUsername("mod-r1@example.com");
        mockMvc.perform(post("/api/reports").with(user(login)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetType\":\"POST\",\"targetId\":" + spamPost.getId() + ",\"reason\":\"SPAM\"}"))
                .andExpect(status().is2xxSuccessful());
        assertThat(fakeLlm.callCount()).isZero();
    }

    @Test
    @DisplayName("없는 신고는 NOT_FOUND")
    void notFound() {
        assertThat(moderationService.moderate(987_654L)).isEqualTo(ModerationService.Outcome.NOT_FOUND);
    }

    // ---- 통계 ----

    @Test
    @DisplayName("하루 통계: 호출·성공·시스템 수, 토큰 합계, 에이전트별 수, 예상 비용(가짜 호출 제외)")
    void dailyStats() {
        LocalDate date = LocalDate.of(2031, 3, 15);
        log(author, AgentType.VISA_QNA, "claude-haiku-5-5", date, true, 1_000_000, 200_000, 1_000_000, 400_000);
        log(author, AgentType.VISA_QNA, "claude-haiku-5-5", date, false, 0, 0, 0, 0);
        log(null, AgentType.MODERATION, "claude-haiku-5-5", date, true, 0, 0, 0, 0);
        log(author, AgentType.PHRASE, "fake", date, true, 500, 100, 0, 0);
        log(author, AgentType.PHRASE, "claude-haiku-5-5", date.plusDays(1), true, 9_999, 9_999, 0, 0);

        AiDailyStats stats = aiStatsService.getDailyStats(date);

        assertThat(stats.date()).isEqualTo(date);
        assertThat(stats.calls()).isEqualTo(4);
        assertThat(stats.successCalls()).isEqualTo(3);
        assertThat(stats.systemCalls()).isEqualTo(1);
        assertThat(stats.inputTokens()).isEqualTo(1_000_500);
        assertThat(stats.outputTokens()).isEqualTo(200_100);
        assertThat(stats.cacheReadTokens()).isEqualTo(1_000_000);
        assertThat(stats.cacheCreationTokens()).isEqualTo(400_000);
        // 0.10 + 0.10 + 0.01 + 0.05 (fake 500/100 토큰 제외)
        assertThat(stats.estimatedCostUsd()).isEqualByComparingTo(new BigDecimal("0.26"));
        assertThat(stats.byAgent()).containsExactly(
                new AiDailyStats.AgentCount(AgentType.VISA_QNA, 2),
                new AiDailyStats.AgentCount(AgentType.PHRASE, 1),
                new AiDailyStats.AgentCount(AgentType.MODERATION, 1));
    }

    @Test
    @DisplayName("기록 없는 날은 0과 빈 목록")
    void emptyDay() {
        AiDailyStats stats = aiStatsService.getDailyStats(LocalDate.of(2031, 1, 1));
        assertThat(stats.calls()).isZero();
        assertThat(stats.inputTokens()).isZero();
        assertThat(stats.estimatedCostUsd()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(stats.byAgent()).isEmpty();
    }

    // ---- helpers ----

    private void log(User user, AgentType agent, String model, LocalDate date, boolean success,
                     long in, long out, long cacheRead, long cacheWrite) {
        AiCallLog log = AiCallLog.reserve(user, agent, model, date);
        log.finish(success, 1, 100, in, out, cacheRead, cacheWrite, success ? null : "INVALID_RESPONSE");
        aiCallLogRepository.save(log);
    }

    private Report report(User reporter, ReportTargetType type, Long targetId, ReportReason reason, String detail) {
        return reportRepository.saveAndFlush(Report.create(reporter, type, targetId, reason, detail));
    }

    private User signup(String email) {
        userService.signup(new SignupRequest(email, "password123", "tester"));
        LoginUser login = (LoginUser) userDetailsService.loadUserByUsername(email);
        return userService.getUserEntity(login.getId());
    }
}
