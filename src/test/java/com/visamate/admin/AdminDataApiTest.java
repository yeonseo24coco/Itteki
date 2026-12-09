package com.visamate.admin;

import com.jayway.jsonpath.JsonPath;
import com.visamate.document.entity.UserDocument;
import com.visamate.task.entity.TaskStatus;
import com.visamate.task.entity.UserTask;
import com.visamate.task.service.UserTaskService;
import com.visamate.user.dto.ProfileUpdateRequest;
import com.visamate.user.dto.SignupRequest;
import com.visamate.user.entity.MilitaryStatus;
import com.visamate.user.service.CustomUserDetailsService;
import com.visamate.user.service.LoginUser;
import com.visamate.user.service.UserService;
import com.visamate.visa.dto.BaseDatesRequest;
import com.visamate.visa.dto.UserVisaCreateRequest;
import com.visamate.visa.entity.Country;
import com.visamate.visa.repository.CountryRepository;
import com.visamate.visa.service.UserVisaService;
import jakarta.persistence.EntityManager;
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

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 관리자 데이터 관리: 공식 문서, 비자 규칙(종류·단계·할 일·서류·접수 기간·공관), 수동 반영, 변경 이력 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminDataApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired UserVisaService userVisaService;
    @Autowired UserTaskService userTaskService;
    @Autowired CountryRepository countryRepository;
    @Autowired EntityManager entityManager;

    RequestPostProcessor admin;
    RequestPostProcessor normal;
    long japanId;

    @BeforeEach
    void setUp() {
        userService.grantAdmin(userService.signup(new SignupRequest("admin@example.com", "password123", "관리자")).id());
        admin = user((LoginUser) userDetailsService.loadUserByUsername("admin@example.com"));
        userService.signup(new SignupRequest("normal@example.com", "password123", "일반"));
        normal = user((LoginUser) userDetailsService.loadUserByUsername("normal@example.com"));
        japanId = countryRepository.findByCode("JP").orElseThrow().getId();
    }

    @Test
    @DisplayName("일반 사용자는 모든 관리 API가 403")
    void forbiddenForUser() throws Exception {
        for (String path : List.of("/api/admin/sources", "/api/admin/countries", "/api/admin/visa-types",
                "/api/admin/offices", "/api/admin/audit-logs", "/api/admin/task-templates/1/impact")) {
            mockMvc.perform(get(path).with(normal)).andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/admin/task-templates/1/apply").with(normal).contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirm\": true}")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("할 일 템플릿: dueRuleOfficial(기본 false)·sourceUrl 저장·조회·수정, http(s)만 허용, 변경 이력에 기록")
    void taskTemplateOfficialAndSourceUrl() throws Exception {
        long visaId = createVisaType("ADMIN_TEST_OFFICIAL");
        long stageId = createStage(visaId, "준비", 1);
        String template = """
                {"stageId": %d, "title": "전입신고", "baseDateType": "MOVE_IN", "offsetDays": 14, "sortOrder": 1%s}
                """;

        // 보내지 않으면 false / null
        long defaultId = id(mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(template.formatted(stageId, "")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.dueRuleOfficial").value(false))
                .andExpect(jsonPath("$.data.sourceUrl").value(nullValue())));

        // http/https가 아니면 400
        for (String bad : List.of("ftp://example.com/a", "javascript:alert(1)", "example.com/a")) {
            mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(template.formatted(stageId, ", \"sourceUrl\": \"" + bad + "\"")))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(template.formatted(stageId, ", \"sourceUrl\": \"https://example.com/" + "a".repeat(500) + "\"")))
                .andExpect(status().isBadRequest());

        // 수정: 값 저장 + 조회에 반영
        String url = "https://www.moj.go.jp/isa/applications/procedures/nyuukokukanri10_00021.html";
        mockMvc.perform(put("/api/admin/task-templates/{id}", defaultId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(template.formatted(stageId, ", \"dueRuleOfficial\": true, \"sourceUrl\": \"" + url + "\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dueRuleOfficial").value(true))
                .andExpect(jsonPath("$.data.sourceUrl").value(url));
        mockMvc.perform(get("/api/admin/visa-types/{id}/task-templates", visaId).with(admin))
                .andExpect(jsonPath("$.data[0].dueRuleOfficial").value(true))
                .andExpect(jsonPath("$.data[0].sourceUrl").value(url));
        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "TASK_TEMPLATE").with(admin))
                .andExpect(jsonPath("$.data.items[0].summary").value(containsString("dueRuleOfficial: false → true")))
                .andExpect(jsonPath("$.data.items[0].summary").value(containsString("sourceUrl")));

        // 빈 문자열은 null로, 생략하면 false로 되돌아간다
        mockMvc.perform(put("/api/admin/task-templates/{id}", defaultId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(template.formatted(stageId, ", \"sourceUrl\": \"\"")))
                .andExpect(jsonPath("$.data.dueRuleOfficial").value(false))
                .andExpect(jsonPath("$.data.sourceUrl").value(nullValue()));
    }

    @Test
    @DisplayName("공식 문서: 검증(http만)·등록·수정·활성 토글·검색·샘플 표시, AI가 읽는 활성 문서에 즉시 반영")
    void sources() throws Exception {
        String body = source("[샘플] 안내문", "https://example.com/a", null, "본문 내용");
        mockMvc.perform(post("/api/admin/sources").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(source("제목", "ftp://example.com/a", null, "본문")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.message").value(containsString("http")));
        mockMvc.perform(post("/api/admin/sources").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(source("제목", "https://example.com/a", null, " ")))
                .andExpect(status().isBadRequest());

        long id = id(mockMvc.perform(post("/api/admin/sources").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sample").value(true))
                .andExpect(jsonPath("$.data.active").value(true))
                .andExpect(jsonPath("$.data.content").value("본문 내용")));
        long normalId = id(mockMvc.perform(post("/api/admin/sources").with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(source("실제 안내", "https://example.com/b", null, "본문"))));

        mockMvc.perform(get("/api/admin/sources/{id}", id).with(admin))
                .andExpect(jsonPath("$.data.content").value("본문 내용"))
                .andExpect(jsonPath("$.data.contentLength").value(5));
        // 목록에는 content가 없다
        mockMvc.perform(get("/api/admin/sources").param("q", "안내").with(admin))
                .andExpect(jsonPath("$.data[?(@.id == %d)].content".formatted(id)).isEmpty())
                .andExpect(jsonPath("$.data[*].id", hasItem((int) id)));

        mockMvc.perform(put("/api/admin/sources/{id}", id).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(source("[샘플] 안내문 개정", "https://example.com/a2", null, "고친 본문")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("[샘플] 안내문 개정"));
        mockMvc.perform(patch("/api/admin/sources/{id}/active", id).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}"))
                .andExpect(jsonPath("$.data.active").value(false));
        mockMvc.perform(get("/api/admin/sources").param("active", "false").with(admin))
                .andExpect(jsonPath("$.data[*].id", hasItem((int) id)))
                .andExpect(jsonPath("$.data[?(@.id == %d)]".formatted(normalId)).isEmpty());
        mockMvc.perform(get("/api/admin/sources/{id}", 999_999).with(admin)).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "SOURCE").with(admin))
                .andExpect(jsonPath("$.data.items[0].action").value("DEACTIVATE"))
                .andExpect(jsonPath("$.data.items[1].summary").value(containsString("title: [샘플] 안내문 → [샘플] 안내문 개정")))
                .andExpect(jsonPath("$.data.items[1].summary").value(containsString("url: ")))
                .andExpect(jsonPath("$.data.items[1].adminNickname").value("관리자"));
    }

    @Test
    @DisplayName("비자 종류·단계: 코드 검증·중복 409, 수정, 비활성(신규 등록 불가), 템플릿이 있는 단계 삭제 409")
    void visaTypesAndStages() throws Exception {
        mockMvc.perform(get("/api/admin/countries").with(admin))
                .andExpect(jsonPath("$.data[?(@.code == 'JP')].name").isNotEmpty());
        String create = """
                {"countryId": %d, "code": "%s", "name": "테스트 비자", "description": "설명", "sortOrder": 90}
                """;
        mockMvc.perform(post("/api/admin/visa-types").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(create.formatted(japanId, "bad code")))
                .andExpect(status().isBadRequest());
        long visaId = id(mockMvc.perform(post("/api/admin/visa-types").with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(create.formatted(japanId, "ADMIN_TEST_1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.taskTemplateCount").value(0))
                .andExpect(jsonPath("$.data.active").value(true)));
        mockMvc.perform(post("/api/admin/visa-types").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(create.formatted(japanId, "ADMIN_TEST_1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_VISA_CODE"));

        mockMvc.perform(put("/api/admin/visa-types/{id}", visaId).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"CHANGED\", \"name\": \"이름 변경\", \"description\": null, \"sortOrder\": 91}"))
                .andExpect(jsonPath("$.data.name").value("이름 변경"))
                .andExpect(jsonPath("$.data.code").value("ADMIN_TEST_1")); // 코드는 못 바꾼다

        long stageId = id(mockMvc.perform(post("/api/admin/visa-types/{id}/stages", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"준비\", \"sortOrder\": 1}"))
                .andExpect(status().isCreated()));
        long emptyStageId = id(mockMvc.perform(post("/api/admin/visa-types/{id}/stages", visaId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"빈 단계\", \"sortOrder\": 2}")));
        mockMvc.perform(put("/api/admin/stages/{id}", stageId).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"신청 준비\", \"sortOrder\": 1}"))
                .andExpect(jsonPath("$.data.name").value("신청 준비"));

        createTaskTemplate(visaId, stageId, "할 일", "DEPARTURE", -10);
        mockMvc.perform(get("/api/admin/visa-types/{id}/stages", visaId).with(admin))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].taskTemplateCount").value(1))
                .andExpect(jsonPath("$.data[1].taskTemplateCount").value(0));
        mockMvc.perform(delete("/api/admin/stages/{id}", stageId).with(admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("STAGE_IN_USE"));
        mockMvc.perform(delete("/api/admin/stages/{id}", emptyStageId).with(admin)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/stages/{id}", emptyStageId).with(admin)).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/admin/visa-types").with(admin))
                .andExpect(jsonPath("$.data[?(@.id == %d)].taskTemplateCount".formatted(visaId)).value(1));
        mockMvc.perform(patch("/api/admin/visa-types/{id}/active", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}"))
                .andExpect(jsonPath("$.data.active").value(false));
        mockMvc.perform(get("/api/visa-types").with(normal))
                .andExpect(jsonPath("$.data[?(@.code == 'ADMIN_TEST_1')]").isEmpty());

        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "STAGE").with(admin))
                .andExpect(jsonPath("$.data.items[0].action").value("DELETE"));
    }

    @Test
    @DisplayName("할 일 템플릿: 기준일/일수 짝 검증, 다른 비자의 단계 거부, 서류 템플릿 CRUD·목록 형태")
    void taskAndDocumentTemplates() throws Exception {
        long visaId = createVisaType("ADMIN_TEST_2");
        long stageId = createStage(visaId, "준비", 1);
        long otherVisaStage = createStage(createVisaType("ADMIN_TEST_3"), "다른 단계", 1);

        String template = """
                {"stageId": %d, "title": "여권 준비", "description": null, "baseDateType": %s, "offsetDays": %s, "sortOrder": 1}
                """;
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(template.formatted(stageId, "\"DEPARTURE\"", "null")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(template.formatted(stageId, "null", "-5")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(template.formatted(stageId, "\"DEPARTURE\"", "5000")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(template.formatted(otherVisaStage, "\"DEPARTURE\"", "-5")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(template.formatted(stageId, "null", "null")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.baseDateType").value(nullValue()))
                .andExpect(jsonPath("$.data.offsetDays").value(nullValue()));

        long templateId = createTaskTemplate(visaId, stageId, "서류 제출", "DEPARTURE", -30);
        mockMvc.perform(put("/api/admin/task-templates/{id}", templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(template.formatted(stageId, "\"ENTRY\"", "7")))
                .andExpect(jsonPath("$.data.baseDateLabel").value("입국일"))
                .andExpect(jsonPath("$.data.offsetDays").value(7));

        long docId = id(mockMvc.perform(post("/api/admin/task-templates/{id}/documents", templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(document("여권", "ALL", 365)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.applicantConditionLabel").value("모든 신청자"))
                .andExpect(jsonPath("$.data.active").value(true)));
        mockMvc.perform(post("/api/admin/task-templates/{id}/documents", templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(document("잘못", "ALL", 9999)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/admin/documents/{id}", docId).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(document("여권 사본", "MILITARY_NOT_COMPLETED", 180)))
                .andExpect(jsonPath("$.data.name").value("여권 사본"))
                .andExpect(jsonPath("$.data.validityDays").value(180));
        mockMvc.perform(patch("/api/admin/documents/{id}/active", docId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}"))
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(get("/api/admin/visa-types/{id}/task-templates", visaId).with(admin))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[?(@.id == %d)].stageName".formatted(templateId)).value("준비"))
                .andExpect(jsonPath("$.data[?(@.id == %d)].documents[0].name".formatted(templateId)).value("여권 사본"))
                .andExpect(jsonPath("$.data[?(@.id == %d)].documents[0].active".formatted(templateId)).value(false))
                .andExpect(jsonPath("$.data[?(@.id == %d)].userTaskCount".formatted(templateId)).value(0));
        mockMvc.perform(patch("/api/admin/task-templates/{id}/active", templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}"))
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "DOCUMENT_TEMPLATE").with(admin))
                .andExpect(jsonPath("$.data.items", hasSize(3)))
                .andExpect(jsonPath("$.data.items[1].summary").value(containsString("name: 여권 → 여권 사본")));
        mockMvc.perform(put("/api/admin/documents/{id}", 999_999).with(admin).contentType(MediaType.APPLICATION_JSON)
                .content(document("x", "ALL", 1))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("접수 기간: 시작≤종료 검증, (비자·연도·회차) 중복 409, 수정·삭제")
    void periods() throws Exception {
        long visaId = createVisaType("ADMIN_TEST_4");
        String body = """
                {"applicationYear": 2027, "roundNo": %d, "startDate": "%s", "endDate": "%s", "note": "메모"}
                """;
        mockMvc.perform(post("/api/admin/visa-types/{id}/periods", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(1, "2027-05-02", "2027-05-01")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.message").value(containsString("시작일")));
        long first = id(mockMvc.perform(post("/api/admin/visa-types/{id}/periods", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(1, "2027-04-01", "2027-04-10")))
                .andExpect(status().isCreated()));
        mockMvc.perform(post("/api/admin/visa-types/{id}/periods", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body.formatted(1, "2027-06-01", "2027-06-10")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_PERIOD"));
        long second = id(mockMvc.perform(post("/api/admin/visa-types/{id}/periods", visaId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted(2, "2027-09-01", "2027-09-10"))));
        mockMvc.perform(put("/api/admin/periods/{id}", second).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(1, "2027-09-01", "2027-09-10")))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/admin/periods/{id}", first).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(1, "2027-04-02", "2027-04-20")))
                .andExpect(jsonPath("$.data.startDate").value("2027-04-02"));
        mockMvc.perform(get("/api/admin/visa-types/{id}/periods", visaId).with(admin))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].roundNo").value(1));
        mockMvc.perform(delete("/api/admin/periods/{id}", second).with(admin)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/admin/periods/{id}", second).with(admin)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "PERIOD").with(admin))
                .andExpect(jsonPath("$.data.items[0].action").value("DELETE"));
    }

    @Test
    @DisplayName("공관: 등록·수정·관할 지역, 같은 나라 다른 공관과 관할이 겹치면 409")
    void offices() throws Exception {
        Country testland = countryRepository.save(Country.create("ZZ", "테스트국"));
        String body = """
                {"countryId": %d, "name": "%s", "address": "주소", "phone": "02-000-0000",
                 "websiteUrl": "https://example.com", "jurisdictions": %s}
                """;
        long a = id(mockMvc.perform(post("/api/admin/offices").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(testland.getId(), "A 공관", "[\"SEOUL\", \"BUSAN\"]")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.jurisdictions[0].code").value("SEOUL"))
                .andExpect(jsonPath("$.data.jurisdictions[0].label").value("서울")));
        mockMvc.perform(post("/api/admin/offices").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(testland.getId(), "B 공관", "[\"BUSAN\"]")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("JURISDICTION_CONFLICT"));
        mockMvc.perform(post("/api/admin/offices").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(testland.getId(), "B 공관", "[\"NOWHERE\"]")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/offices").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("https://example.com", "ftp://x").formatted(testland.getId(), "B 공관", "[]")))
                .andExpect(status().isBadRequest());
        long b = id(mockMvc.perform(post("/api/admin/offices").with(admin).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted(testland.getId(), "B 공관", "[\"DAEGU\"]"))));
        mockMvc.perform(put("/api/admin/offices/{id}", b).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(testland.getId(), "B 공관", "[\"SEOUL\"]")))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/admin/offices/{id}", a).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(testland.getId(), "A 공관(이전)", "[\"SEOUL\"]")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("A 공관(이전)"))
                .andExpect(jsonPath("$.data.jurisdictions", hasSize(1)));
        mockMvc.perform(get("/api/admin/offices").with(admin))
                .andExpect(jsonPath("$.data[*].name", hasItem("B 공관")));
        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "OFFICE").with(admin))
                .andExpect(jsonPath("$.data.items[0].summary").value(containsString("jurisdictions: [SEOUL, BUSAN] → [SEOUL]")));
    }

    @Test
    @DisplayName("비활성 서류 템플릿은 신규 생성·프로필 동기화에서 제외, 비활성 할 일 템플릿은 신규 등록자에게 안 생긴다")
    void inactiveTemplatesExcluded() throws Exception {
        Rule rule = setUpRule("ADMIN_TEST_5");
        mockMvc.perform(patch("/api/admin/documents/{id}/active", rule.militaryDocId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}")).andExpect(status().isOk());

        long newcomer = signup("newcomer@example.com");
        long userVisaId = register(newcomer, rule.visaId, "2027-03-01");
        assertThat(documentNames(newcomer)).containsExactly("여권");

        // 프로필이 미필로 바뀌어도 비활성 서류는 추가되지 않는다
        userService.updateProfile(newcomer, new ProfileUpdateRequest(null, null, MilitaryStatus.NOT_COMPLETED));
        entityManager.flush();
        entityManager.clear();
        assertThat(documentNames(newcomer)).containsExactly("여권");

        mockMvc.perform(patch("/api/admin/task-templates/{id}/active", rule.templateId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}")).andExpect(status().isOk());
        long second = signup("second@example.com");
        register(second, rule.visaId, "2027-03-01");
        assertThat(tasksOf(second)).isEmpty();
        assertThat(userVisaId).isPositive();
    }

    @Test
    @DisplayName("영향 미리보기는 읽기 전용·숫자 정확, 수동 반영은 미완료 할 일만 갱신(손댄 서류 유지·완료 불변), confirm 필요")
    void impactAndApply() throws Exception {
        Rule rule = setUpRule("ADMIN_TEST_6");

        long u1 = signup("u1@example.com");
        long u2 = signup("u2@example.com");
        userService.updateProfile(u2, new ProfileUpdateRequest(null, null, MilitaryStatus.COMPLETED));
        long u3 = signup("u3@example.com");
        long u4 = signup("u4@example.com");
        for (long userId : List.of(u1, u2, u3, u4)) {
            register(userId, rule.visaId, "2027-03-01");
        }
        assertThat(documentNames(u1)).containsExactly("여권", "병역 서류");
        assertThat(documentNames(u2)).containsExactly("여권");

        // u3: 완료한 할 일 / u4: 병역 서류를 이미 손댐
        userTaskService.changeStatus(u3, tasksOf(u3).get(0).getId(), TaskStatus.DONE);
        UserDocument touched = tasksOf(u4).get(0).getDocuments().stream()
                .filter(d -> d.getDocumentTemplate().getName().equals("병역 서류")).findFirst().orElseThrow();
        touched.markReady(LocalDate.of(2027, 1, 5));
        entityManager.flush();

        // 규칙 수정: 마감 -30 → -45일, 병역 서류 비활성, 새 서류(건강진단서) 추가
        mockMvc.perform(put("/api/admin/task-templates/{id}", rule.templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stageId": %d, "title": "서류 준비", "baseDateType": "DEPARTURE", "offsetDays": -45, "sortOrder": 1}
                                """.formatted(rule.stageId)))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/admin/documents/{id}/active", rule.militaryDocId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"active\": false}")).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/task-templates/{id}/documents", rule.templateId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content(document("건강진단서", "ALL", 90)))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/admin/visa-types/{id}/task-templates", rule.visaId).with(admin))
                .andExpect(jsonPath("$.data[0].userTaskCount").value(4));

        String snapshot = snapshot();
        mockMvc.perform(get("/api/admin/task-templates/{id}/impact", rule.templateId).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openTaskCount").value(3))
                .andExpect(jsonPath("$.data.affectedUserCount").value(3))
                .andExpect(jsonPath("$.data.closedTaskCount").value(1))
                .andExpect(jsonPath("$.data.dueDateChangeCount").value(3))
                .andExpect(jsonPath("$.data.documentsToAddCount").value(3))      // 건강진단서 × u1·u2·u4
                .andExpect(jsonPath("$.data.documentsToRemoveCount").value(1));  // u1의 손대지 않은 병역 서류
        assertThat(snapshot()).as("미리보기는 데이터를 바꾸지 않는다").isEqualTo(snapshot);

        String body = "{\"confirm\": true}";
        mockMvc.perform(post("/api/admin/task-templates/{id}/apply", rule.templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/task-templates/{id}/apply", rule.templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"confirm\": false}"))
                .andExpect(status().isBadRequest());
        assertThat(snapshot()).isEqualTo(snapshot);

        mockMvc.perform(post("/api/admin/task-templates/{id}/apply", rule.templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updatedTasks").value(3))
                .andExpect(jsonPath("$.data.addedDocuments").value(3))
                .andExpect(jsonPath("$.data.removedDocuments").value(1))
                .andExpect(jsonPath("$.data.skippedClosed").value(1));

        entityManager.flush();
        entityManager.clear();
        assertThat(tasksOf(u1).get(0).getDueDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(tasksOf(u2).get(0).getDueDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(tasksOf(u3).get(0).getDueDate()).as("완료한 할 일은 그대로").isEqualTo(LocalDate.of(2027, 1, 30));
        assertThat(documentNames(u1)).containsExactlyInAnyOrder("여권", "건강진단서");
        assertThat(documentNames(u2)).containsExactlyInAnyOrder("여권", "건강진단서");
        assertThat(documentNames(u3)).as("완료한 할 일의 서류는 그대로").containsExactlyInAnyOrder("여권", "병역 서류");
        assertThat(documentNames(u4)).as("손댄 서류는 유지").containsExactlyInAnyOrder("여권", "병역 서류", "건강진단서");

        // 다시 미리보기하면 더 바뀔 것이 없다
        mockMvc.perform(get("/api/admin/task-templates/{id}/impact", rule.templateId).with(admin))
                .andExpect(jsonPath("$.data.dueDateChangeCount").value(0))
                .andExpect(jsonPath("$.data.documentsToAddCount").value(0))
                .andExpect(jsonPath("$.data.documentsToRemoveCount").value(0));

        mockMvc.perform(get("/api/admin/audit-logs").param("targetType", "TASK_TEMPLATE").with(admin))
                .andExpect(jsonPath("$.data.items[0].action").value("APPLY"))
                .andExpect(jsonPath("$.data.items[0].summary").value(containsString("서류 +3/-1")))
                .andExpect(jsonPath("$.data.items[1].summary").value(containsString("offsetDays: -30 → -45")));
        mockMvc.perform(get("/api/admin/audit-logs").param("size", "1").with(admin))
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.hasNext").value(true));
    }

    @Test
    @DisplayName("할 일 템플릿에 START_DATE(입사일)를 저장하고 영향 미리보기·반영이 입사일 기준으로 동작한다")
    void startDateTemplate() throws Exception {
        long visaId = createVisaType("ADMIN_TEST_START");
        long stageId = createStage(visaId, "정착", 1);
        mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stageId": %d, "title": "입사 서류", "baseDateType": "START_DATE", "offsetDays": 7, "sortOrder": 1}
                                """.formatted(stageId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.baseDateType").value("START_DATE"))
                .andExpect(jsonPath("$.data.baseDateLabel").value("입사일"));
        long templateId = ((Number) JsonPath.read(mockMvc.perform(get("/api/admin/visa-types/{id}/task-templates", visaId)
                .with(admin)).andReturn().getResponse().getContentAsString(), "$.data[0].id")).longValue();

        long userId = signup("start@example.com");
        userVisaService.register(userId, new UserVisaCreateRequest(visaId,
                new BaseDatesRequest(null, null, null, null, LocalDate.of(2027, 4, 1))));
        assertThat(tasksOf(userId).get(0).getDueDate()).isEqualTo(LocalDate.of(2027, 4, 8));

        mockMvc.perform(put("/api/admin/task-templates/{id}", templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stageId": %d, "title": "입사 서류", "baseDateType": "START_DATE", "offsetDays": 14, "sortOrder": 1}
                                """.formatted(stageId)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/task-templates/{id}/impact", templateId).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openTaskCount").value(1))
                .andExpect(jsonPath("$.data.dueDateChangeCount").value(1));
        mockMvc.perform(post("/api/admin/task-templates/{id}/apply", templateId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"confirm\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updatedTasks").value(1));
        entityManager.flush();
        entityManager.clear();
        assertThat(tasksOf(userId).get(0).getDueDate()).isEqualTo(LocalDate.of(2027, 4, 15));
    }

    // ---- 도우미 ----

    private record Rule(long visaId, long stageId, long templateId, long passportDocId, long militaryDocId) {
    }

    /** 비자 종류 + 단계 + 할 일 템플릿(출국 30일 전) + 서류(여권: 모두, 병역 서류: 미필자) */
    private Rule setUpRule(String code) throws Exception {
        long visaId = createVisaType(code);
        long stageId = createStage(visaId, "준비", 1);
        long templateId = createTaskTemplate(visaId, stageId, "서류 준비", "DEPARTURE", -30);
        long passport = id(mockMvc.perform(post("/api/admin/task-templates/{id}/documents", templateId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content(document("여권", "ALL", 3650))));
        long military = id(mockMvc.perform(post("/api/admin/task-templates/{id}/documents", templateId).with(admin)
                .contentType(MediaType.APPLICATION_JSON).content(document("병역 서류", "MILITARY_NOT_COMPLETED", 30))));
        return new Rule(visaId, stageId, templateId, passport, military);
    }

    private long createVisaType(String code) throws Exception {
        return id(mockMvc.perform(post("/api/admin/visa-types").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"countryId": %d, "code": "%s", "name": "%s", "sortOrder": 90}
                                """.formatted(japanId, code, code)))
                .andExpect(status().isCreated()));
    }

    private long createStage(long visaId, String name, int sortOrder) throws Exception {
        return id(mockMvc.perform(post("/api/admin/visa-types/{id}/stages", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"%s\", \"sortOrder\": %d}".formatted(name, sortOrder)))
                .andExpect(status().isCreated()));
    }

    private long createTaskTemplate(long visaId, long stageId, String title, String baseDateType, int offsetDays)
            throws Exception {
        return id(mockMvc.perform(post("/api/admin/visa-types/{id}/task-templates", visaId).with(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stageId": %d, "title": "%s", "baseDateType": "%s", "offsetDays": %d, "sortOrder": 1}
                                """.formatted(stageId, title, baseDateType, offsetDays)))
                .andExpect(status().isCreated()));
    }

    private static String document(String name, String condition, int validityDays) {
        return """
                {"name": "%s", "description": null, "issuer": "정부24", "validityDays": %d, "formVersion": "v1",
                 "applicantCondition": "%s", "required": true, "sortOrder": 1}
                """.formatted(name, validityDays, condition);
    }

    private static String source(String title, String url, Long visaTypeId, String content) {
        return """
                {"title": "%s", "url": "%s", "publisher": "외교부", "visaTypeId": %s, "content": "%s",
                 "retrievedOn": "2027-01-01"}
                """.formatted(title, url, visaTypeId, content);
    }

    private static long id(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private long signup(String email) {
        return userService.signup(new SignupRequest(email, "password123", "회원")).id();
    }

    private long register(long userId, long visaTypeId, String departure) {
        LocalDate date = LocalDate.parse(departure);
        return userVisaService.register(userId, new UserVisaCreateRequest(visaTypeId,
                new BaseDatesRequest(date, date, null, null, null))).id();
    }

    private List<UserTask> tasksOf(long userId) {
        return entityManager.createQuery("""
                        select distinct t from UserTask t
                        join fetch t.userVisa v left join fetch t.documents d left join fetch d.documentTemplate
                        where v.user.id = :userId order by t.id
                        """, UserTask.class)
                .setParameter("userId", userId).getResultList();
    }

    private List<String> documentNames(long userId) {
        return tasksOf(userId).stream().flatMap(t -> t.getDocuments().stream())
                .map(d -> d.getDocumentTemplate().getName())
                .sorted(java.util.Comparator.comparing((String name) -> !name.equals("여권")).thenComparing(name -> name))
                .collect(Collectors.toList());
    }

    /** 모든 사용자 할 일의 상태·마감일·서류를 한 문자열로 (변경 여부 비교용) */
    private String snapshot() {
        entityManager.flush();
        entityManager.clear();
        return entityManager.createQuery("""
                        select distinct t from UserTask t left join fetch t.documents d left join fetch d.documentTemplate
                        order by t.id
                        """, UserTask.class).getResultList().stream()
                .map(t -> t.getId() + ":" + t.getStatus() + ":" + t.getDueDate() + ":"
                        + t.getDocuments().stream().map(d -> d.getDocumentTemplate().getId() + "/" + d.getStatus())
                        .sorted().collect(Collectors.joining(",")))
                .collect(Collectors.joining("|"));
    }
}
