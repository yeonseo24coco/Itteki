package com.visamate.user.controller;

import com.jayway.jsonpath.JsonPath;
import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.UserVisaStatus;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.CountryRepository;
import com.visamate.visa.repository.StageRepository;
import com.visamate.visa.repository.UserVisaRepository;
import com.visamate.visa.repository.VisaTypeRepository;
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
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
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
 * 프로필 조회·수정 → 등록된 비자의 서류·관할 공관 자동 갱신, 서류 체크(PATCH)와 유효기간 판정.
 * 테스트 전용 비자 종류를 만들고, 관할 공관은 샘플 데이터(서울=대사관, 부산=총영사관)를 쓴다. 오늘 = 2027-01-01 고정.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(ProfileAndDocumentApiTest.FixedClockConfig.class)
class ProfileAndDocumentApiTest {

    private static final String SEOUL_OFFICE = "주대한민국 일본국대사관";
    private static final String BUSAN_OFFICE = "주부산 일본국총영사관";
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
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired CountryRepository countryRepository;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired StageRepository stageRepository;
    @Autowired TaskTemplateRepository taskTemplateRepository;
    @Autowired DocumentTemplateRepository documentTemplateRepository;
    @Autowired UserVisaRepository userVisaRepository;

    VisaType testVisa;
    RequestPostProcessor me;
    RequestPostProcessor other;

    @BeforeEach
    void setUp() {
        Country japan = countryRepository.findByCode("JP").orElseThrow();
        testVisa = visaTypeRepository.save(VisaType.create(japan, "TEST_PROFILE_VISA", "프로필 테스트 비자", null, 98));
        Stage prepare = stageRepository.save(Stage.create(testVisa, "준비", 1));
        // 출국 30일 전 마감
        TaskTemplate docs = taskTemplateRepository.save(
                TaskTemplate.create(testVisa, prepare, "서류 준비", null, BaseDateType.DEPARTURE, -30, 1));
        documentTemplateRepository.save(DocumentTemplate.create(docs, "잔고증명서", null, "은행", 30,
                ApplicantCondition.ALL, true, 1));
        documentTemplateRepository.save(DocumentTemplate.create(docs, PERMIT, null, "병무청", null,
                ApplicantCondition.MILITARY_NOT_COMPLETED, true, 2));

        me = login("me@example.com");
        other = login("other@example.com");
    }

    @Test
    @DisplayName("옵션은 enum 순서대로, 새 회원 프로필은 모두 null, 저장하면 코드와 라벨을 돌려준다")
    void profileCrud() throws Exception {
        mockMvc.perform(get("/api/profile/options").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.regions.length()").value(17))
                .andExpect(jsonPath("$.data.regions[0].code").value("SEOUL"))
                .andExpect(jsonPath("$.data.regions[0].label").value("서울"))
                .andExpect(jsonPath("$.data.militaryStatuses[*].code",
                        contains("NOT_APPLICABLE", "NOT_COMPLETED", "COMPLETED", "EXEMPT")))
                .andExpect(jsonPath("$.data.militaryStatuses[1].label").value("미필"));

        mockMvc.perform(get("/api/users/me/profile").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.birthDate").value(nullValue()))
                .andExpect(jsonPath("$.data.residenceRegion").value(nullValue()))
                .andExpect(jsonPath("$.data.residenceRegionLabel").value(nullValue()))
                .andExpect(jsonPath("$.data.militaryStatus").value(nullValue()))
                .andExpect(jsonPath("$.data.militaryStatusLabel").value(nullValue()));

        putProfile(me, """
                {"birthDate": "2000-05-05", "residenceRegion": "BUSAN", "militaryStatus": "COMPLETED"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.birthDate").value("2000-05-05"))
                .andExpect(jsonPath("$.data.residenceRegion").value("BUSAN"))
                .andExpect(jsonPath("$.data.residenceRegionLabel").value("부산"))
                .andExpect(jsonPath("$.data.militaryStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.data.militaryStatusLabel").value("군필"));

        mockMvc.perform(get("/api/users/me/profile").with(me))
                .andExpect(jsonPath("$.data.residenceRegion").value("BUSAN"));

        // null로 되돌리기
        putProfile(me, "{\"birthDate\": null, \"residenceRegion\": null, \"militaryStatus\": null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.birthDate").value(nullValue()))
                .andExpect(jsonPath("$.data.residenceRegionLabel").value(nullValue()));

        // 다른 사용자 프로필은 영향 없음
        mockMvc.perform(get("/api/users/me/profile").with(other))
                .andExpect(jsonPath("$.data.birthDate").value(nullValue()));
    }

    @Test
    @DisplayName("미래 생년월일·잘못된 코드는 400, 미로그인은 401")
    void invalidProfile() throws Exception {
        putProfile(me, "{\"birthDate\": \"2027-01-02\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        // 오늘은 허용
        putProfile(me, "{\"birthDate\": \"2027-01-01\"}").andExpect(status().isOk());
        putProfile(me, "{\"residenceRegion\": \"TOKYO\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/users/me/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("병역 변경 시 조건부 서류: 군필 → 미준비 서류 삭제, 미필 → 다시 추가(중복 없음)")
    void militaryChangeSyncsDocuments() throws Exception {
        long visaId = register(me);
        assertThat(documentNames(me, visaId)).containsExactly("잔고증명서", PERMIT);

        putProfile(me, "{\"militaryStatus\": \"COMPLETED\"}").andExpect(status().isOk());
        assertThat(documentNames(me, visaId)).containsExactly("잔고증명서");

        putProfile(me, "{\"militaryStatus\": \"NOT_COMPLETED\"}").andExpect(status().isOk());
        assertThat(documentNames(me, visaId)).containsExactly("잔고증명서", PERMIT);

        // 같은 값으로 다시 저장해도 중복 추가 없음
        putProfile(me, "{\"militaryStatus\": \"NOT_COMPLETED\"}").andExpect(status().isOk());
        assertThat(documentNames(me, visaId)).containsExactly("잔고증명서", PERMIT);
    }

    @Test
    @DisplayName("준비 완료로 표시한 조건부 서류는 군필로 바꿔도 남는다")
    void touchedDocumentIsKept() throws Exception {
        long visaId = register(me);
        long permitId = documentId(me, visaId, PERMIT);

        patchDocument(me, permitId, "{\"status\": \"READY\", \"issuedDate\": null}")
                .andExpect(status().isOk());

        putProfile(me, "{\"militaryStatus\": \"COMPLETED\"}").andExpect(status().isOk());
        assertThat(documentNames(me, visaId)).containsExactly("잔고증명서", PERMIT);

        // 다시 미필로 돌려도 중복 추가되지 않는다
        putProfile(me, "{\"militaryStatus\": \"NOT_COMPLETED\"}").andExpect(status().isOk());
        assertThat(documentNames(me, visaId)).containsExactly("잔고증명서", PERMIT);
    }

    @Test
    @DisplayName("거주지 변경 시 신청 준비(PREPARING) 비자만 관할 공관이 바뀐다")
    void regionChangeReassignsOfficeOnlyWhilePreparing() throws Exception {
        putProfile(me, "{\"residenceRegion\": \"SEOUL\"}").andExpect(status().isOk());
        long preparingId = register(me);
        long appliedId = register(me);
        userVisaRepository.findById(appliedId).orElseThrow().changeStatus(UserVisaStatus.APPLIED);
        assertOffice(preparingId, SEOUL_OFFICE);
        assertOffice(appliedId, SEOUL_OFFICE);

        putProfile(me, "{\"residenceRegion\": \"BUSAN\"}").andExpect(status().isOk());
        assertOffice(preparingId, BUSAN_OFFICE);
        assertOffice(appliedId, SEOUL_OFFICE);

        // 거주지를 지우면 준비 중 비자의 공관도 비운다
        putProfile(me, "{\"residenceRegion\": null}").andExpect(status().isOk());
        mockMvc.perform(get("/api/user-visas/{id}", preparingId).with(me))
                .andExpect(jsonPath("$.data.officeName").value(nullValue()));
        assertOffice(appliedId, SEOUL_OFFICE);
    }

    @Test
    @DisplayName("서류 PATCH: 상태·발급일과 유효기간 판정, 타임라인에도 반영")
    void patchDocumentAndValidity() throws Exception {
        // 출국 2027-03-01 → 서류 준비 마감 2027-01-30
        long visaId = register(me);
        long balanceId = documentId(me, visaId, "잔고증명서");
        long permitId = documentId(me, visaId, PERMIT);

        // 등록 직후: 유효기간 있는 서류는 UNKNOWN, 없는 서류는 NONE
        mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(visaId)).with(me))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[0].validityDays").value(30))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[0].validity").value("UNKNOWN"))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[0].validityMessage")
                        .value("발급일을 입력하면 유효기간을 확인할 수 있어요"))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[1].validityDays").value(nullValue()))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[1].validity").value("NONE"))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[1].validityMessage").value(nullValue()));

        // 2026-12-20 발급 → 2027-01-19 만료 < 마감 01-30
        patchDocument(me, balanceId, "{\"status\": \"READY\", \"issuedDate\": \"2026-12-20\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(balanceId))
                .andExpect(jsonPath("$.data.name").value("잔고증명서"))
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andExpect(jsonPath("$.data.issuedDate").value("2026-12-20"))
                .andExpect(jsonPath("$.data.validityDays").value(30))
                .andExpect(jsonPath("$.data.expiresOn").value("2027-01-19"))
                .andExpect(jsonPath("$.data.validity").value("EXPIRES_BEFORE_DUE"))
                .andExpect(jsonPath("$.data.validityMessage").value("마감일 전에 유효기간이 끝나요 (2027-01-19 만료)"));

        // 오늘 발급 → 2027-01-31 만료 ≥ 마감
        patchDocument(me, balanceId, "{\"status\": \"READY\", \"issuedDate\": \"2027-01-01\"}")
                .andExpect(jsonPath("$.data.validity").value("OK"))
                .andExpect(jsonPath("$.data.validityMessage").value("2027-01-31까지 유효"));

        // 이미 만료
        patchDocument(me, balanceId, "{\"status\": \"READY\", \"issuedDate\": \"2026-11-01\"}")
                .andExpect(jsonPath("$.data.expiresOn").value("2026-12-01"))
                .andExpect(jsonPath("$.data.validity").value("EXPIRED"));

        // 타임라인에도 같은 판정
        mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(visaId)).with(me))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[0].validity").value("EXPIRED"))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[0].expiresOn").value("2026-12-01"));

        // 제출 완료 → NONE
        patchDocument(me, balanceId, "{\"status\": \"SUBMITTED\", \"issuedDate\": \"2026-11-01\"}")
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.issuedDate").value("2026-11-01"))
                .andExpect(jsonPath("$.data.validity").value("NONE"))
                .andExpect(jsonPath("$.data.expiresOn").value(nullValue()));

        // NOT_READY면 발급일을 비운다
        patchDocument(me, balanceId, "{\"status\": \"NOT_READY\", \"issuedDate\": \"2026-12-20\"}")
                .andExpect(jsonPath("$.data.status").value("NOT_READY"))
                .andExpect(jsonPath("$.data.issuedDate").value(nullValue()))
                .andExpect(jsonPath("$.data.validity").value("UNKNOWN"));

        // 유효기간 없는 서류
        patchDocument(me, permitId, "{\"status\": \"READY\", \"issuedDate\": \"2026-12-20\"}")
                .andExpect(jsonPath("$.data.conditionLabel").value("병역 미필자"))
                .andExpect(jsonPath("$.data.validity").value("NONE"))
                .andExpect(jsonPath("$.data.validityMessage").value(nullValue()));
    }

    @Test
    @DisplayName("서류 PATCH: 남의 서류·없는 서류 404, 미래 발급일·상태 누락 400")
    void patchDocumentErrors() throws Exception {
        long visaId = register(me);
        long balanceId = documentId(me, visaId, "잔고증명서");

        patchDocument(other, balanceId, "{\"status\": \"READY\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DOCUMENT_NOT_FOUND"));
        patchDocument(me, 999_999L, "{\"status\": \"READY\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DOCUMENT_NOT_FOUND"));
        patchDocument(me, balanceId, "{\"status\": \"READY\", \"issuedDate\": \"2027-01-02\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        patchDocument(me, balanceId, "{\"issuedDate\": \"2026-12-01\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        patchDocument(me, balanceId, "{\"status\": \"LOST\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }

    // ---- helpers ----

    private org.springframework.test.web.servlet.ResultActions putProfile(RequestPostProcessor who, String body)
            throws Exception {
        return mockMvc.perform(put("/api/users/me/profile").with(who).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private org.springframework.test.web.servlet.ResultActions patchDocument(RequestPostProcessor who, long id,
                                                                            String body) throws Exception {
        return mockMvc.perform(patch("/api/documents/{id}", id).with(who).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long register(RequestPostProcessor who) throws Exception {
        String res = mockMvc.perform(post("/api/user-visas").with(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"visaTypeId": %d, "baseDates": {"departureDate": "2027-03-01"}}
                                """.formatted(testVisa.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.data.id")).longValue();
    }

    private String timeline(RequestPostProcessor who, long visaId) throws Exception {
        return mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(visaId)).with(who))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private List<String> documentNames(RequestPostProcessor who, long visaId) throws Exception {
        return JsonPath.read(timeline(who, visaId), "$.data.stages[0].tasks[0].documents[*].name");
    }

    private long documentId(RequestPostProcessor who, long visaId, String name) throws Exception {
        List<Number> ids = JsonPath.read(timeline(who, visaId),
                "$.data.stages[0].tasks[0].documents[?(@.name == '" + name + "')].id");
        return ids.get(0).longValue();
    }

    private void assertOffice(long visaId, String officeName) throws Exception {
        mockMvc.perform(get("/api/user-visas/{id}", visaId).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.officeName").value(officeName));
    }

    private RequestPostProcessor login(String email) {
        userService.signup(new SignupRequest(email, "password123", "tester"));
        return user((LoginUser) userDetailsService.loadUserByUsername(email));
    }
}
