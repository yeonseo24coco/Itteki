package com.visamate.phrase;

import com.jayway.jsonpath.JsonPath;
import com.visamate.phrase.entity.Phrase;
import com.visamate.phrase.entity.PhraseCategory;
import com.visamate.phrase.repository.PhraseRepository;
import com.visamate.phrase.repository.UserPhraseRepository;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.tip.entity.Tip;
import com.visamate.tip.repository.TipRepository;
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

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 일본어 표현(카테고리·필터·즐겨찾기)과 꿀팁 API, 타임라인의 taskTemplateId.
 * local 프로필이라 샘플 표현·꿀팁도 들어 있으므로, 정확한 개수는 테스트 템플릿으로만 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PhraseTipApiTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserService userService;
    @Autowired CustomUserDetailsService userDetailsService;
    @Autowired CountryRepository countryRepository;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired StageRepository stageRepository;
    @Autowired TaskTemplateRepository taskTemplateRepository;
    @Autowired PhraseRepository phraseRepository;
    @Autowired UserPhraseRepository userPhraseRepository;
    @Autowired TipRepository tipRepository;

    VisaType testVisa;
    TaskTemplate templateA;
    TaskTemplate templateB;
    TaskTemplate templateC;
    Phrase bankLate;   // BANK, A, sortOrder 2
    Phrase bankEarly;  // BANK, A, sortOrder 1
    Phrase hospital;   // HOSPITAL, B
    Phrase daily;      // DAILY, 템플릿 없음
    Tip tipA2;
    Tip tipA1;
    Tip tipB;
    RequestPostProcessor me;
    RequestPostProcessor other;
    LoginUser meUser;

    @BeforeEach
    void setUp() {
        Country japan = countryRepository.findByCode("JP").orElseThrow();
        testVisa = visaTypeRepository.save(VisaType.create(japan, "TEST_PHRASE_VISA", "표현 테스트 비자", null, 96));
        Stage stage = stageRepository.save(Stage.create(testVisa, "정착", 1));
        templateA = template(stage, "테스트 계좌 개설", 1);
        templateB = template(stage, "테스트 병원 가기", 2);
        templateC = template(stage, "테스트 팁 없음", 3);

        bankLate = phraseRepository.save(Phrase.create(PhraseCategory.BANK, templateA, "상황2", "뜻2", "日本語2", "にほんご2", 2));
        bankEarly = phraseRepository.save(Phrase.create(PhraseCategory.BANK, templateA, "상황1", "뜻1", "日本語1", "にほんご1", 1));
        hospital = phraseRepository.save(Phrase.create(PhraseCategory.HOSPITAL, templateB, "병원", "아파요", "痛いです", "いたいです", 1));
        daily = phraseRepository.save(Phrase.create(PhraseCategory.DAILY, null, "길", "역", "駅", "えき", 1));

        tipA2 = tipRepository.save(Tip.create(templateA, "A 두번째", "내용 A2", 2));
        tipA1 = tipRepository.save(Tip.create(templateA, "A 첫번째", "내용 A1", 1));
        Tip inactive = Tip.create(templateA, "숨김", "비활성", 0);
        inactive.deactivate();
        tipRepository.save(inactive);
        tipB = tipRepository.save(Tip.create(templateB, "B", "내용 B", 1));

        me = login("phrase-me@example.com");
        meUser = (LoginUser) userDetailsService.loadUserByUsername("phrase-me@example.com");
        other = login("phrase-other@example.com");
    }

    // ---- 카테고리 ----

    @Test
    @DisplayName("카테고리 목록은 enum 순서이고 count는 그 카테고리 표현 수다")
    void categories() throws Exception {
        String body = mockMvc.perform(get("/api/phrases/categories").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(PhraseCategory.values().length))
                .andExpect(jsonPath("$.data[1].code").value("BANK"))
                .andExpect(jsonPath("$.data[1].label").value("은행"))
                .andReturn().getResponse().getContentAsString();

        List<String> codes = JsonPath.read(body, "$.data[*].code");
        assertThat(codes).containsExactly(Arrays.stream(PhraseCategory.values()).map(Enum::name).toArray(String[]::new));
        for (PhraseCategory category : PhraseCategory.values()) {
            List<Number> count = JsonPath.read(body, "$.data[?(@.code == '" + category.name() + "')].count");
            assertThat(count.get(0).longValue())
                    .as(category.name())
                    .isEqualTo(phraseRepository.findByCategory(category).size());
        }
    }

    // ---- 목록 필터 ----

    @Test
    @DisplayName("category 필터: 그 카테고리 표현만, 라벨·템플릿 id 포함")
    void filterByCategory() throws Exception {
        String body = phrases(me, "category", "HOSPITAL")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<String> categories = JsonPath.read(body, "$.data[*].category");
        assertThat(categories).isNotEmpty().allMatch("HOSPITAL"::equals);
        assertThat(categories).hasSize(phraseRepository.findByCategory(PhraseCategory.HOSPITAL).size());

        List<Number> templateIds = JsonPath.read(body, "$.data[?(@.id == " + hospital.getId() + ")].taskTemplateId");
        assertThat(templateIds.get(0).longValue()).isEqualTo(templateB.getId());
        List<String> labels = JsonPath.read(body, "$.data[?(@.id == " + hospital.getId() + ")].categoryLabel");
        assertThat(labels).containsExactly("병원");
        List<String> readings = JsonPath.read(body, "$.data[?(@.id == " + hospital.getId() + ")].reading");
        assertThat(readings).containsExactly("いたいです");
    }

    @Test
    @DisplayName("taskTemplateIds 필터: 그 템플릿 표현만 카테고리·sortOrder 순으로, 빈 값이면 []")
    void filterByTaskTemplates() throws Exception {
        String body = phrases(me, "taskTemplateIds", templateB.getId() + "," + templateA.getId() + "," + templateC.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].favorite").value(false))
                .andReturn().getResponse().getContentAsString();
        assertThat(ids(body)).containsExactly(bankEarly.getId(), bankLate.getId(), hospital.getId());

        phrases(me, "taskTemplateIds", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    @DisplayName("필터 없으면 전체 (템플릿 없는 표현은 taskTemplateId null)")
    void listAll() throws Exception {
        String body = mockMvc.perform(get("/api/phrases").with(me))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(ids(body)).hasSize((int) phraseRepository.count())
                .contains(bankEarly.getId(), bankLate.getId(), hospital.getId(), daily.getId());
        List<Object> templateIds = JsonPath.read(body, "$.data[?(@.id == " + daily.getId() + ")].taskTemplateId");
        assertThat(templateIds).containsExactly((Object) null);
    }

    @Test
    @DisplayName("잘못된 카테고리·필터 두 개 동시 지정은 400")
    void invalidFilters() throws Exception {
        phrases(me, "category", "NOPE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/phrases").param("category", "BANK").param("favorite", "true").with(me))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_INPUT"));
    }

    // ---- 즐겨찾기 ----

    @Test
    @DisplayName("즐겨찾기 PUT을 두 번 해도 1개만, 목록·favorite 필터에 반영된다")
    void addFavoriteIdempotent() throws Exception {
        favorite(me, bankLate.getId(), true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorite").value(true));
        favorite(me, bankLate.getId(), true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorite").value(true));

        assertThat(userPhraseRepository.findPhraseIdsByUserId(meUser.getId())).containsExactly(bankLate.getId());

        String favorites = phrases(me, "favorite", "true")
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].favorite").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(ids(favorites)).containsExactly(bankLate.getId());

        String byTemplate = phrases(me, "taskTemplateIds", String.valueOf(templateA.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Boolean>>read(byTemplate, "$.data[?(@.id == " + bankLate.getId() + ")].favorite"))
                .containsExactly(true);
        assertThat(JsonPath.<List<Boolean>>read(byTemplate, "$.data[?(@.id == " + bankEarly.getId() + ")].favorite"))
                .containsExactly(false);
    }

    @Test
    @DisplayName("DELETE 후 favorite=false, 다시 DELETE해도 200")
    void removeFavorite() throws Exception {
        favorite(me, hospital.getId(), true).andExpect(status().isOk());

        favorite(me, hospital.getId(), false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorite").value(false));
        favorite(me, hospital.getId(), false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorite").value(false));

        phrases(me, "favorite", "true").andExpect(jsonPath("$.data.length()").value(0));
        String body = phrases(me, "taskTemplateIds", String.valueOf(templateB.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Boolean>>read(body, "$.data[*].favorite")).containsExactly(false);
    }

    @Test
    @DisplayName("다른 사용자의 즐겨찾기와 섞이지 않는다")
    void favoritesPerUser() throws Exception {
        favorite(me, bankEarly.getId(), true).andExpect(status().isOk());
        favorite(other, hospital.getId(), true).andExpect(status().isOk());

        assertThat(ids(phrases(me, "favorite", "true").andReturn().getResponse().getContentAsString()))
                .containsExactly(bankEarly.getId());
        assertThat(ids(phrases(other, "favorite", "true").andReturn().getResponse().getContentAsString()))
                .containsExactly(hospital.getId());

        String all = phrases(me, "taskTemplateIds", templateA.getId() + "," + templateB.getId())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Boolean>>read(all, "$.data[?(@.id == " + hospital.getId() + ")].favorite"))
                .containsExactly(false);

        // other가 해제해도 내 즐겨찾기는 그대로
        favorite(other, bankEarly.getId(), false).andExpect(status().isOk());
        assertThat(ids(phrases(me, "favorite", "true").andReturn().getResponse().getContentAsString()))
                .containsExactly(bankEarly.getId());
    }

    @Test
    @DisplayName("없는 표현 즐겨찾기는 404 PHRASE_NOT_FOUND")
    void favoriteNotFound() throws Exception {
        favorite(me, 999_999L, true)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PHRASE_NOT_FOUND"));
        favorite(me, 999_999L, false)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PHRASE_NOT_FOUND"));
    }

    // ---- 꿀팁 ----

    @Test
    @DisplayName("꿀팁: 활성만, 템플릿·sortOrder 순. 빈 값·누락이면 []")
    void tips() throws Exception {
        String body = mockMvc.perform(get("/api/tips")
                        .param("taskTemplateIds", templateC.getId() + "," + templateB.getId() + "," + templateA.getId())
                        .with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].title").value("A 첫번째"))
                .andExpect(jsonPath("$.data[0].content").value("내용 A1"))
                .andExpect(jsonPath("$.data[0].taskTemplateId").value(templateA.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(ids(body)).containsExactly(tipA1.getId(), tipA2.getId(), tipB.getId());

        mockMvc.perform(get("/api/tips").param("taskTemplateIds", "").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
        mockMvc.perform(get("/api/tips").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    @DisplayName("샘플 데이터: 표현 20~30개·모든 카테고리, 꿀팁은 모두 [샘플] 표기")
    void sampleData() {
        Set<Long> testPhraseIds = Set.of(bankEarly.getId(), bankLate.getId(), hospital.getId(), daily.getId());
        List<Phrase> samples = phraseRepository.findAll().stream()
                .filter(p -> !testPhraseIds.contains(p.getId())).toList();
        assertThat(samples).hasSizeBetween(20, 30);
        assertThat(samples.stream().map(Phrase::getCategory).collect(Collectors.toSet()))
                .containsExactlyInAnyOrder(PhraseCategory.values());

        Set<Long> testTemplateIds = Set.of(templateA.getId(), templateB.getId(), templateC.getId());
        List<Tip> sampleTips = tipRepository.findAll().stream()
                .filter(t -> !testTemplateIds.contains(t.getTaskTemplate().getId())).toList();
        assertThat(sampleTips).isNotEmpty().allMatch(t -> t.getContent().endsWith(" [샘플]"));
        assertThat(sampleTips.stream().map(t -> t.getTaskTemplate().getId()).distinct().count()).isBetween(6L, 13L);
    }

    // ---- 타임라인 ----

    @Test
    @DisplayName("타임라인의 각 할 일에 taskTemplateId가 들어 있다")
    void timelineHasTaskTemplateId() throws Exception {
        String res = mockMvc.perform(post("/api/user-visas").with(me).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visaTypeId\": %d, \"baseDates\": {\"departureDate\": \"2027-03-01\"}}"
                                .formatted(testVisa.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long visaId = ((Number) JsonPath.read(res, "$.data.id")).longValue();

        String timeline = mockMvc.perform(get("/api/tasks").param("userVisaId", String.valueOf(visaId)).with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stages[0].tasks[0].title").value("테스트 계좌 개설"))
                .andReturn().getResponse().getContentAsString();
        List<Number> templateIds = JsonPath.read(timeline, "$.data.stages[0].tasks[*].taskTemplateId");
        assertThat(templateIds.stream().map(Number::longValue).toList())
                .containsExactly(templateA.getId(), templateB.getId(), templateC.getId());
    }

    // ---- helpers ----

    private TaskTemplate template(Stage stage, String title, int order) {
        return taskTemplateRepository.save(
                TaskTemplate.create(testVisa, stage, title, null, BaseDateType.DEPARTURE, -10, order));
    }

    private ResultActions phrases(RequestPostProcessor who, String param, String value) throws Exception {
        return mockMvc.perform(get("/api/phrases").param(param, value).with(who));
    }

    private ResultActions favorite(RequestPostProcessor who, long phraseId, boolean on) throws Exception {
        return mockMvc.perform((on ? put("/api/phrases/{id}/favorite", phraseId)
                : delete("/api/phrases/{id}/favorite", phraseId)).with(who).with(csrf()));
    }

    private static List<Long> ids(String body) {
        List<Number> ids = JsonPath.read(body, "$.data[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    private RequestPostProcessor login(String email) {
        userService.signup(new SignupRequest(email, "password123", "tester"));
        return user((LoginUser) userDetailsService.loadUserByUsername(email));
    }
}
