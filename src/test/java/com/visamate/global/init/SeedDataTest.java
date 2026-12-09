package com.visamate.global.init;

import com.jayway.jsonpath.JsonPath;
import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.source.entity.OfficialSource;
import com.visamate.source.repository.OfficialSourceRepository;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.entity.Region;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.UserService;
import com.visamate.visa.entity.ApplicationPeriod;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Office;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.ApplicationPeriodRepository;
import com.visamate.visa.repository.OfficeRepository;
import com.visamate.visa.repository.VisaTypeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 조사된 공식 값(docs/research/)으로 채운 시드 데이터 검증. local 프로필이라 SampleDataLoader가 실행된다 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SeedDataTest {

    private static final String WH = "JP_WORKING_HOLIDAY";
    private static final String STUDENT = "JP_STUDENT";
    private static final String WORK = "JP_WORK_ENGINEER_HUMANITIES";

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired OfficeRepository officeRepository;
    @Autowired ApplicationPeriodRepository periodRepository;
    @Autowired TaskTemplateRepository taskTemplateRepository;
    @Autowired DocumentTemplateRepository documentTemplateRepository;
    @Autowired OfficialSourceRepository officialSourceRepository;

    @Test
    @DisplayName("공관 관할: 공식 열거 그대로이고 세종은 어느 공관에도 없다")
    void officeJurisdictions() {
        Map<String, Set<Region>> byName = officeRepository.findAll().stream()
                .collect(Collectors.toMap(Office::getName, o -> EnumSet.copyOf(o.getJurisdictions())));

        assertThat(byName.get("주대한민국 일본국대사관")).containsExactlyInAnyOrder(Region.SEOUL, Region.INCHEON,
                Region.DAEJEON, Region.GWANGJU, Region.GYEONGGI, Region.GANGWON, Region.CHUNGNAM, Region.CHUNGBUK,
                Region.JEONNAM, Region.JEONBUK);
        assertThat(byName.get("주부산 일본국총영사관")).containsExactlyInAnyOrder(Region.BUSAN, Region.DAEGU,
                Region.ULSAN, Region.GYEONGNAM, Region.GYEONGBUK);
        assertThat(byName.get("주제주 일본국총영사관")).containsExactly(Region.JEJU);
        assertThat(byName.values().stream().flatMap(Set::stream)).doesNotContain(Region.SEJONG);
        assertThat(officeRepository.findAll()).allSatisfy(o -> assertThat(o.getWebsiteUrl()).startsWith("https://"));
    }

    @Test
    @DisplayName("워킹홀리데이 접수 기간: 2026년 4개 분기, 2027년은 없다")
    void workingHolidayPeriods() {
        VisaType wh = visaTypeRepository.findByCode(WH).orElseThrow();
        List<ApplicationPeriod> periods = periodRepository.findByVisaTypeIdOrderByApplicationYearDescRoundNoAsc(wh.getId());

        assertThat(periods).hasSize(4).allSatisfy(p -> assertThat(p.getApplicationYear()).isEqualTo(2026));
        assertThat(periods.get(0).getStartDate()).isEqualTo(LocalDate.of(2026, 1, 19));
        assertThat(periods.get(0).getEndDate()).isEqualTo(LocalDate.of(2026, 1, 23));
        assertThat(periods.get(3).getStartDate()).isEqualTo(LocalDate.of(2026, 10, 12));
        assertThat(periods.get(3).getEndDate()).isEqualTo(LocalDate.of(2026, 10, 16));
        assertThat(periods.get(2).getNote()).contains("달라요");
    }

    @Test
    @DisplayName("할 일: 공식 기한은 dueRuleOfficial=true + 출처, 권장 일정은 false")
    void officialAndRecommendedTasks() {
        Map<String, TaskTemplate> wh = templates(WH);
        assertOfficial(wh.get("전입신고"), BaseDateType.MOVE_IN, 14);
        assertOfficial(wh.get("국민건강보험 가입"), BaseDateType.MOVE_IN, 14);
        assertRecommended(wh.get("비자 신청 서류 준비"));
        assertRecommended(wh.get("항공권 예약"));
        assertRecommended(wh.get("해외여행자보험 가입"));
        assertRecommended(wh.get("지정 대리신청기관을 통해 접수 기간에 비자 신청"));
        assertThat(wh.get("지정 대리신청기관을 통해 접수 기간에 비자 신청").getDescription()).contains("2027년 일정은 아직 공개되지 않았어요");
        assertThat(wh).doesNotContainKey("관할 공관에 비자 신청");

        Map<String, TaskTemplate> student = templates(STUDENT);
        assertOfficial(student.get("전입신고"), BaseDateType.MOVE_IN, 14);
        assertOfficial(student.get("재류기간 갱신 신청 시작"), BaseDateType.RESIDENCE_EXPIRY, -90);
        assertThat(student.get("자격외활동허가 신청 (아르바이트 시)").getDescription()).contains("28시간");
        assertThat(student.get("자격외활동허가 신청 (아르바이트 시)").hasDueDateRule()).isFalse();
        assertRecommended(student.get("비자 신청"));

        Map<String, TaskTemplate> work = templates(WORK);
        assertOfficial(work.get("재류카드 주소 기재 확인"), BaseDateType.MOVE_IN, 14);
        assertOfficial(work.get("회사의 건강보험·후생연금 가입 확인(사업주 신고 5일 이내)"), BaseDateType.START_DATE, 5);
        assertRecommended(work.get("재류자격인정증명서(COE) 수령 — 회사 신청"));
        assertThat(work).doesNotContainKey("건강보험·연금 가입 서류 제출");
    }

    @Test
    @DisplayName("규칙이 없는 할 일은 dueRuleOfficial=false이고, 모든 sourceUrl은 http(s)이며 샘플 문구가 없다")
    void taskInvariants() {
        List<TaskTemplate> all = taskTemplateRepository.findAll();
        assertThat(all).isNotEmpty().allSatisfy(t -> {
            if (!t.hasDueDateRule()) {
                assertThat(t.isDueRuleOfficial()).as(t.getTitle()).isFalse();
            }
            if (t.isDueRuleOfficial()) {
                assertThat(t.getSourceUrl()).as(t.getTitle()).isNotNull();
            }
            if (t.getSourceUrl() != null) {
                assertThat(t.getSourceUrl()).matches("^https?://\\S+$").hasSizeLessThanOrEqualTo(500).doesNotContain("example.com");
            }
            assertThat(String.valueOf(t.getDescription())).as(t.getTitle()).doesNotContain("[샘플]");
            if (t.hasDueDateRule() && !t.isDueRuleOfficial()) {
                assertThat(t.getDescription()).as(t.getTitle()).contains("권장 일정");
            }
        });
    }

    @Test
    @DisplayName("서류: 국외여행허가서는 없고, 워홀 서류는 공식 목록, 유효기간은 근거 있는 것만")
    void documents() {
        List<DocumentTemplate> all = documentTemplateRepository.findAll();
        assertThat(all).extracting(DocumentTemplate::getName).doesNotContain("국외여행허가서");
        assertThat(all).allSatisfy(d -> assertThat(String.valueOf(d.getDescription())).doesNotContain("[샘플]"));

        Map<String, DocumentTemplate> wh = docsOf(WH, "비자 신청 서류 준비");
        assertThat(wh.keySet()).containsExactlyInAnyOrder("여권 사본", "사증 신청서", "증명사진", "이력서", "사유서", "계획서",
                "조사표", "기본증명서(상세)", "주민등록초본", "재학·졸업증명서", "잔고증명서", "출입국사실증명서", "병역 관련 증빙");
        assertThat(wh.get("증명사진").getValidityDays()).isEqualTo(180);
        assertThat(wh.get("잔고증명서").getValidityDays()).isNull();
        assertThat(wh.get("병역 관련 증빙").getApplicantCondition()).isEqualTo(ApplicantCondition.MILITARY_NOT_COMPLETED);

        for (String code : List.of(STUDENT, WORK)) {
            Map<String, DocumentTemplate> docs = docsOf(code, "비자 신청");
            assertThat(docs.keySet()).containsExactlyInAnyOrder("비자 신청서", "여권", "증명사진", "주민등록 서류",
                    "재류자격인정증명서(COE)");
            assertThat(docs.get("주민등록 서류").getValidityDays()).isEqualTo(90);
            assertThat(docs.get("재류자격인정증명서(COE)").getValidityDays()).isEqualTo(90);
        }
    }

    @Test
    @DisplayName("공식 문서: [샘플]·example.com 없이 실제 http(s) 주소, 확인일 2026-12-09, 본문에 확인일 문구")
    void officialSources() {
        List<OfficialSource> sources = officialSourceRepository.findAll();
        assertThat(sources.size()).isGreaterThanOrEqualTo(8);
        assertThat(sources).allSatisfy(s -> {
            assertThat(s.getTitle()).doesNotContain("[샘플]");
            assertThat(s.getUrl()).matches("^https?://\\S+$").doesNotContain("example.com");
            assertThat(s.getPublisher()).doesNotContain("샘플");
            assertThat(s.getRetrievedOn()).isEqualTo(LocalDate.of(2026, 12, 9));
            assertThat(s.getContent()).contains("확인일 2026-12-09, 정책은 바뀔 수 있어요").doesNotContain("[샘플]");
        });
        assertThat(sources).extracting(OfficialSource::getUrl).contains(
                "https://www.kr.emb-japan.go.jp/itpr_ko/visa_application.html",
                "https://whic.mofa.go.kr/whic/notice/board_view.jsp?idx=16579",
                "https://www.moj.go.jp/isa/applications/procedures/16-1.html",
                "https://www.moj.go.jp/isa/applications/procedures/16-3.html",
                "https://www.moj.go.jp/isa/applications/procedures/nyuukokukanri10_00021.html",
                "https://www.moj.go.jp/isa/applications/status/gijinkoku.html",
                "https://www.nenkin.go.jp/service/kounen/tekiyo/hihokensha1/20150422.html");
    }

    @Test
    @DisplayName("타임라인 응답에 dueRuleOfficial·sourceUrl이 실려 나온다")
    void timelineExposesOfficialFlag() throws Exception {
        long userId = userService.signup(new SignupRequest("seed@example.com", "password123", "seed")).id();
        var me = user(userDetailsService.loadUserByUsername("seed@example.com"));
        long whId = visaTypeRepository.findByCode(WH).orElseThrow().getId();
        String res = mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visaTypeId\": %d, \"baseDates\": {\"departureDate\": \"2027-05-01\", \"moveInDate\": \"2027-05-10\"}}"
                                .formatted(whId)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long userVisaId = ((Number) JsonPath.read(res, "$.data.id")).longValue();

        String timeline = mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        List<Boolean> moveIn = JsonPath.read(timeline, "$.data.stages[*].tasks[?(@.title == '전입신고')].dueRuleOfficial");
        List<String> moveInUrl = JsonPath.read(timeline, "$.data.stages[*].tasks[?(@.title == '전입신고')].sourceUrl");
        List<String> moveInDue = JsonPath.read(timeline, "$.data.stages[*].tasks[?(@.title == '전입신고')].dueDate");
        assertThat(moveIn).containsExactly(true);
        assertThat(moveInUrl.get(0)).startsWith("https://www.moj.go.jp/");
        assertThat(moveInDue).containsExactly("2027-05-24");

        List<Boolean> flight = JsonPath.read(timeline, "$.data.stages[*].tasks[?(@.title == '항공권 예약')].dueRuleOfficial");
        List<Object> flightUrl = JsonPath.read(timeline, "$.data.stages[*].tasks[?(@.title == '항공권 예약')].sourceUrl");
        assertThat(flight).containsExactly(false);
        assertThat(flightUrl).containsExactly((Object) null);
        assertThat(userId).isPositive();
    }

    private Map<String, TaskTemplate> templates(String visaCode) {
        VisaType visaType = visaTypeRepository.findByCode(visaCode).orElseThrow();
        return taskTemplateRepository.findActiveByVisaTypeId(visaType.getId()).stream()
                .collect(Collectors.toMap(TaskTemplate::getTitle, Function.identity()));
    }

    private Map<String, DocumentTemplate> docsOf(String visaCode, String taskTitle) {
        TaskTemplate task = templates(visaCode).get(taskTitle);
        return documentTemplateRepository.findByTaskTemplateIds(List.of(task.getId())).stream()
                .collect(Collectors.toMap(DocumentTemplate::getName, Function.identity()));
    }

    private static void assertOfficial(TaskTemplate t, BaseDateType base, int offset) {
        assertThat(t).isNotNull();
        assertThat(t.getBaseDateType()).as(t.getTitle()).isEqualTo(base);
        assertThat(t.getOffsetDays()).as(t.getTitle()).isEqualTo(offset);
        assertThat(t.isDueRuleOfficial()).as(t.getTitle()).isTrue();
        assertThat(t.getSourceUrl()).as(t.getTitle()).startsWith("http");
    }

    private static void assertRecommended(TaskTemplate t) {
        assertThat(t).isNotNull();
        assertThat(t.hasDueDateRule()).as(t.getTitle()).isTrue();
        assertThat(t.isDueRuleOfficial()).as(t.getTitle()).isFalse();
        assertThat(t.getDescription()).as(t.getTitle()).contains("공식 기한이 아닌 권장 일정이에요");
    }
}
