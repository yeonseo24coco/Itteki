package com.visamate.visa.controller;

import com.jayway.jsonpath.JsonPath;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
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
 * 입사일(START_DATE) 기준일과 비자 종류별 baseDateTypes. 샘플 데이터(취업 비자 포함)로 검증한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EmploymentVisaApiTest {

    private static final String WORK = "JP_WORK_ENGINEER_HUMANITIES";

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;

    RequestPostProcessor me;

    @BeforeEach
    void setUp() {
        userService.signup(new SignupRequest("worker@example.com", "password123", "tester"));
        me = user(userDetailsService.loadUserByUsername("worker@example.com"));
    }

    @Test
    @DisplayName("GET /api/visa-types: 비자별로 쓰는 기준일이 고정 순서로 나온다")
    void visaTypesExposeBaseDateTypes() throws Exception {
        mockMvc.perform(get("/api/visa-types").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.code == 'JP_WORKING_HOLIDAY')].baseDateTypes")
                        .value(contains(contains("DEPARTURE", "ENTRY", "MOVE_IN"))))
                .andExpect(jsonPath("$.data[?(@.code == 'JP_STUDENT')].baseDateTypes")
                        .value(contains(contains("DEPARTURE", "MOVE_IN", "RESIDENCE_EXPIRY"))))
                .andExpect(jsonPath("$.data[?(@.code == '" + WORK + "')].baseDateTypes")
                        .value(contains(contains("DEPARTURE", "MOVE_IN", "START_DATE", "RESIDENCE_EXPIRY"))))
                .andExpect(jsonPath("$.data[?(@.code == '" + WORK + "')].name").value(contains("취업 (기술·인문지식·국제업무)")));
    }

    @Test
    @DisplayName("취업 비자 등록 → 입사일 기반 마감일 계산, 기준일 변경 시 미완료 할 일만 재계산, 응답에 baseDateTypes")
    void registerAndRecalculateByStartDate() throws Exception {
        long visaTypeId = workVisaTypeId();
        String res = mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visaTypeId\": %d, \"baseDates\": {\"startDate\": \"2027-04-01\"}}".formatted(visaTypeId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.baseDates.startDate").value("2027-04-01"))
                .andExpect(jsonPath("$.data.baseDateTypes")
                        .value(contains("DEPARTURE", "MOVE_IN", "START_DATE", "RESIDENCE_EXPIRY")))
                .andReturn().getResponse().getContentAsString();
        long userVisaId = ((Number) JsonPath.read(res, "$.data.id")).longValue();

        mockMvc.perform(get("/api/user-visas/{id}", userVisaId).with(me))
                .andExpect(jsonPath("$.data.baseDateTypes", hasSize(4)));
        mockMvc.perform(get("/api/user-visas").with(me))
                .andExpect(jsonPath("$.data[0].baseDateTypes", hasSize(4)));

        String timeline = mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(14))
                .andExpect(due("재류자격인정증명서(COE) 수령 — 회사 신청", "2027-01-31"))
                .andExpect(due("입사 첫날 준비", "2027-04-01"))
                .andExpect(due("급여 계좌 개설", "2027-04-08"))
                .andExpect(due("회사의 건강보험·후생연금 가입 확인(사업주 신고 5일 이내)", "2027-04-06"))
                // 출국일·전입일을 모르면 기한 미정
                .andExpect(jsonPath("$.data.stages[*].tasks[?(@.title == '비자 신청')].dueDate").value(contains(nullValue())))
                .andReturn().getResponse().getContentAsString();

        // COE 할 일을 완료 처리 → 기준일이 바뀌어도 기한 유지
        long coeId = ((Number) ((java.util.List<?>) JsonPath.read(timeline,
                "$.data.stages[*].tasks[?(@.title == '재류자격인정증명서(COE) 수령 — 회사 신청')].id")).get(0)).longValue();
        mockMvc.perform(patch("/api/tasks/{id}/status", coeId).with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/user-visas/{id}/base-dates", userVisaId).with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"startDate\": \"2027-05-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.baseDates.startDate").value("2027-05-01"));

        mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andExpect(due("재류자격인정증명서(COE) 수령 — 회사 신청", "2027-01-31"))
                .andExpect(due("입사 첫날 준비", "2027-05-01"))
                .andExpect(due("급여 계좌 개설", "2027-05-08"))
                .andExpect(due("회사의 건강보험·후생연금 가입 확인(사업주 신고 5일 이내)", "2027-05-06"));
    }

    @Test
    @DisplayName("입사일이 입국일보다 앞서면 400, 입국일과 같은 날은 허용")
    void startDateBeforeEntryRejected() throws Exception {
        long visaTypeId = workVisaTypeId();
        mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"visaTypeId": %d, "baseDates": {"entryDate": "2027-03-10", "startDate": "2027-03-01"}}
                                """.formatted(visaTypeId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.error.message").value(org.hamcrest.Matchers.containsString("입사일")));
        mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"visaTypeId": %d, "baseDates": {"entryDate": "2027-03-10", "startDate": "2027-03-10"}}
                                """.formatted(visaTypeId)))
                .andExpect(status().isCreated());
    }

    private static org.springframework.test.web.servlet.ResultMatcher due(String title, String date) {
        return jsonPath("$.data.stages[*].tasks[?(@.title == '" + title + "')].dueDate").value(contains(date));
    }

    private long workVisaTypeId() throws Exception {
        String res = mockMvc.perform(get("/api/visa-types").with(me)).andReturn().getResponse().getContentAsString();
        return ((Number) ((java.util.List<?>) JsonPath.read(res, "$.data[?(@.code == '" + WORK + "')].id")).get(0)).longValue();
    }
}
