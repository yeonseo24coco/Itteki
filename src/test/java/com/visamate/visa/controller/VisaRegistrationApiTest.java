package com.visamate.visa.controller;

import com.jayway.jsonpath.JsonPath;
import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.entity.MilitaryStatus;
import com.visamate.user.entity.Region;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.UserService;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.CountryRepository;
import com.visamate.visa.repository.StageRepository;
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
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.hamcrest.Matchers.hasItems;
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
 * 비자 등록 → 할 일 자동 생성 → 타임라인 → 상태 변경 → 기준일 변경 재계산.
 * 샘플 데이터와 독립적으로, 테스트 전용 비자 종류와 템플릿을 만들어 검증한다. 오늘 = 2027-01-01 고정.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(VisaRegistrationApiTest.FixedClockConfig.class)
class VisaRegistrationApiTest {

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

    VisaType testVisa;
    RequestPostProcessor me;
    RequestPostProcessor other;

    @BeforeEach
    void setUp() {
        Country japan = countryRepository.findByCode("JP").orElseThrow(); // 샘플 데이터의 국가
        testVisa = visaTypeRepository.save(VisaType.create(japan, "TEST_VISA", "테스트 비자", null, 99));
        Stage prepare = stageRepository.save(Stage.create(testVisa, "준비", 1));
        Stage settle = stageRepository.save(Stage.create(testVisa, "정착", 2));
        Stage stay = stageRepository.save(Stage.create(testVisa, "체류", 3));

        TaskTemplate docs = taskTemplateRepository.save(
                TaskTemplate.create(testVisa, prepare, "서류 준비", null, BaseDateType.DEPARTURE, -30, 1));
        documentTemplateRepository.save(DocumentTemplate.create(docs, "여권", null, null, null, ApplicantCondition.ALL, true, 1));
        documentTemplateRepository.save(DocumentTemplate.create(docs, "국외여행허가서", null, null, null,
                ApplicantCondition.MILITARY_NOT_COMPLETED, true, 2));
        taskTemplateRepository.save(TaskTemplate.create(testVisa, settle, "전입신고", null, BaseDateType.MOVE_IN, 14, 1));
        taskTemplateRepository.save(TaskTemplate.create(testVisa, settle, "귀국 정리", null, null, null, 2));
        taskTemplateRepository.save(
                TaskTemplate.create(testVisa, stay, "재류기간 갱신", null, BaseDateType.RESIDENCE_EXPIRY, -90, 1));

        me = login("me@example.com");
        other = login("other@example.com");
    }

    @Test
    @DisplayName("등록하면 단계별 할 일과 서류가 생기고, 기준일 변경 시 미완료 할 일만 재계산된다")
    void registerAndRecalculate() throws Exception {
        mockMvc.perform(get("/api/visa-types").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].code", hasItems("JP_WORKING_HOLIDAY", "JP_STUDENT", "TEST_VISA")));

        long userVisaId = register(me, """
                {"visaTypeId": %d, "baseDates": {"departureDate": "2027-03-01"}}
                """.formatted(testVisa.getId()));

        String timeline = mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(4))
                .andExpect(jsonPath("$.data.closedCount").value(0))
                .andExpect(jsonPath("$.data.stages[*].name", hasItems("준비", "정착", "체류")))
                // 출국 30일 전, 오늘(1/1)부터 29일 남음
                .andExpect(jsonPath("$.data.stages[0].tasks[0].dueDate").value("2027-01-30"))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].daysLeft").value(29))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].dueRule").value("출국일 30일 전"))
                // 프로필(병역) 미입력 → 조건부 서류도 포함
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents.length()").value(2))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[1].conditionLabel").value("병역 미필자"))
                // 전입일 미입력 → 기한 미정 + 필요한 기준일 안내
                .andExpect(jsonPath("$.data.stages[1].tasks[0].dueDate").value(nullValue()))
                .andExpect(jsonPath("$.data.stages[1].tasks[0].missingBaseDate").value("전입일"))
                // 기한 규칙 없는 할 일
                .andExpect(jsonPath("$.data.stages[1].tasks[1].dueRule").value(nullValue()))
                .andReturn().getResponse().getContentAsString();

        long docsTaskId = ((Number) JsonPath.read(timeline, "$.data.stages[0].tasks[0].id")).longValue();
        mockMvc.perform(patch("/api/tasks/{id}/status", docsTaskId).with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DONE"));

        mockMvc.perform(put("/api/user-visas/{id}/base-dates", userVisaId).with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"departureDate": "2027-04-01", "entryDate": "2027-04-01",
                                 "moveInDate": "2027-04-05", "residenceExpiryDate": "2028-04-01"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.baseDates.moveInDate").value("2027-04-05"));

        mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andExpect(jsonPath("$.data.closedCount").value(1))
                // 완료한 할 일은 출국일이 바뀌어도 기한 유지
                .andExpect(jsonPath("$.data.stages[0].tasks[0].dueDate").value("2027-01-30"))
                .andExpect(jsonPath("$.data.stages[1].tasks[0].dueDate").value("2027-04-19"))
                .andExpect(jsonPath("$.data.stages[2].tasks[0].dueDate").value("2028-01-02"));
    }

    @Test
    @DisplayName("병역 상태가 군필이면 조건부 서류는 빠지고, 거주지로 관할 공관이 정해진다")
    void profileFiltersDocumentsAndResolvesOffice() throws Exception {
        Long myId = userService.getUserEntity(userDetails("me@example.com").getId()).getId();
        userService.findProfile(myId).orElseThrow().update(null, Region.SEOUL, MilitaryStatus.COMPLETED);

        long userVisaId = register(me, "{\"visaTypeId\": %d}".formatted(testVisa.getId()));

        mockMvc.perform(get("/api/user-visas/{id}", userVisaId).with(me))
                .andExpect(jsonPath("$.data.officeName").value("주대한민국 일본국대사관"));
        mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents.length()").value(1))
                .andExpect(jsonPath("$.data.stages[0].tasks[0].documents[0].name").value("여권"));
    }

    @Test
    @DisplayName("남의 비자·할 일은 404")
    void otherUsersDataIsHidden() throws Exception {
        long userVisaId = register(me, "{\"visaTypeId\": %d}".formatted(testVisa.getId()));
        String timeline = mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(me))
                .andReturn().getResponse().getContentAsString();
        long taskId = ((Number) JsonPath.read(timeline, "$.data.stages[0].tasks[0].id")).longValue();

        mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(userVisaId)).with(other))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("VISA_NOT_FOUND"));
        mockMvc.perform(patch("/api/tasks/{id}/status", taskId).with(other).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"DONE\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TASK_NOT_FOUND"));
    }

    @Test
    @DisplayName("날짜 순서가 틀리거나 없는 비자 종류면 등록 실패")
    void invalidRequests() throws Exception {
        mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"visaTypeId": %d, "baseDates": {"departureDate": "2027-03-01", "entryDate": "2027-02-01"}}
                                """.formatted(testVisa.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));

        testVisa.deactivate();
        mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visaTypeId\": %d}".formatted(testVisa.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("VISA_TYPE_NOT_FOUND"));
    }

    private long register(RequestPostProcessor who, String body) throws Exception {
        String res = mockMvc.perform(post("/api/user-visas").with(who).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(res, "$.data.id")).longValue();
    }

    private RequestPostProcessor login(String email) {
        userService.signup(new SignupRequest(email, "password123", "tester"));
        return user(userDetails(email));
    }

    private com.visamate.user.service.LoginUser userDetails(String email) {
        UserDetails details = userDetailsService.loadUserByUsername(email);
        return (com.visamate.user.service.LoginUser) details;
    }
}
