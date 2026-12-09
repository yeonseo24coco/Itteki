package com.visamate.global.init;

import com.visamate.document.entity.ApplicantCondition;
import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.repository.DocumentTemplateRepository;
import com.visamate.phrase.entity.Phrase;
import com.visamate.phrase.entity.PhraseCategory;
import com.visamate.phrase.repository.PhraseRepository;
import com.visamate.source.entity.OfficialSource;
import com.visamate.source.repository.OfficialSourceRepository;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.task.repository.TaskTemplateRepository;
import com.visamate.tip.entity.Tip;
import com.visamate.tip.repository.TipRepository;
import com.visamate.user.entity.Region;
import com.visamate.visa.entity.ApplicationPeriod;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Office;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
import com.visamate.visa.repository.ApplicationPeriodRepository;
import com.visamate.visa.repository.CountryRepository;
import com.visamate.visa.repository.OfficeRepository;
import com.visamate.visa.repository.StageRepository;
import com.visamate.visa.repository.VisaTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 로컬 개발용 규칙 데이터 (워킹홀리데이, 유학, 취업) + 상황별 일본어 표현 + 할 일별 꿀팁
 * + AI Q&A 근거 문서(OfficialSource).
 *
 * 비자 규칙 데이터는 docs/research/ 의 공식 출처 조사(2026-12-09)에서 "확인됨"으로 분류된 값만 단정적으로 쓴다.
 * - 공식 근거가 있는 기한: 할 일 템플릿 dueRuleOfficial=true + sourceUrl (전입신고 14일 등)
 * - 우리가 권장하는 일정(출국 N일 전 준비 등): dueRuleOfficial=false, 설명에 "권장 일정"임을 밝힘
 * - "부분 확인" 항목은 설명에 "(공식 원문 확인 필요)"를 붙이고, "확인 불가" 항목은 넣지 않는다.
 * 일본어 표현·꿀팁은 아직 샘플이다(꿀팁은 공식 규정·숫자·기한을 단정하지 않고 끝에 [샘플]을 붙인다).
 * 관할 지역 등 정책은 바뀔 수 있으므로 운영 전 공식 페이지에서 다시 확인한다 (마일스톤 M2).
 *
 * 데이터 묶음(비자 규칙 / 표현 / 꿀팁)마다 이미 있으면 건너뛰므로 MySQL에서 여러 번 실행해도 중복되지 않는다.
 * 표현·꿀팁은 할 일 템플릿을 (비자 코드, 제목)으로 찾아 연결하므로, 비자 규칙이 먼저 들어간 DB에도 나중에 추가된다.
 */
@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class SampleDataLoader implements ApplicationRunner {

    private static final String SAMPLE_SUFFIX = " [샘플]";
    private static final String RECOMMENDED = " 공식 기한이 아닌 권장 일정이에요.";
    private static final String CHECKED_ON = "\n확인일 2026-12-09, 정책은 바뀔 수 있어요.";
    private static final LocalDate RETRIEVED_ON = LocalDate.of(2026, 12, 9);
    private static final String WH = "JP_WORKING_HOLIDAY";
    private static final String STUDENT = "JP_STUDENT";
    private static final String WORK = "JP_WORK_ENGINEER_HUMANITIES";

    // 공식 페이지 (docs/research/ 에 나온 실제 URL)
    private static final String EMB_VISA_APPLICATION = "https://www.kr.emb-japan.go.jp/itpr_ko/visa_application.html";
    private static final String EMB_WH_DOCUMENTS = "https://www.kr.emb-japan.go.jp/itpr_ko/visa_working_documents.html";
    private static final String EMB_ZAIRYU = "https://www.kr.emb-japan.go.jp/itpr_ko/visa_zairyu.html";
    private static final String WHIC_INFO = "https://whic.mofa.go.kr/whic/nation/info.jsp?boardNo=100012";
    private static final String WHIC_2026 = "https://whic.mofa.go.kr/whic/notice/board_view.jsp?idx=16579";
    private static final String ISA_COE = "https://www.moj.go.jp/isa/applications/procedures/16-1.html";
    private static final String ISA_RENEW = "https://www.moj.go.jp/isa/applications/procedures/16-3.html";
    private static final String ISA_ADDRESS = "https://www.moj.go.jp/isa/applications/procedures/nyuukokukanri10_00021.html";
    private static final String ISA_ORG_REPORT = "https://www.moj.go.jp/isa/applications/procedures/nyuukokukanri10_00015.html";
    private static final String ISA_STUDENT = "https://www.moj.go.jp/isa/applications/status/student";
    private static final String ISA_STUDENT_WORK_PERMIT = "https://www.moj.go.jp/isa/applications/procedures/nyuukokukanri07_00003.html";
    private static final String ISA_GIJINKOKU = "https://www.moj.go.jp/isa/applications/status/gijinkoku.html";
    private static final String NENKIN_ACQUIRE = "https://www.nenkin.go.jp/service/kounen/tekiyo/hihokensha1/20150422.html";
    private static final String JPS_ENROLL = "https://www.nenkin.go.jp/international/english/purpose/enroll/index.html";
    private static final String JPS_LUMP_SUM = "http://www.nenkin.go.jp/international/english/japanese-system/benefit/payment.html";
    private static final String NTA_LUMP_SUM = "https://www.nta.go.jp/english/taxes/individual/12005.htm";
    private static final String MY_NUMBER = "https://www.kojinbango-card.go.jp/en/";
    private static final String MINATO_MOVING = "https://www.city.minato.tokyo.jp/easyjp/en/moving/residentregistration/moving.html";
    private static final String MINATO_NHI = "https://www.city.minato.tokyo.jp/easyjp/en/moving/nationalhealthinsurance/system.html";

    private final CountryRepository countryRepository;
    private final VisaTypeRepository visaTypeRepository;
    private final StageRepository stageRepository;
    private final OfficeRepository officeRepository;
    private final ApplicationPeriodRepository periodRepository;
    private final TaskTemplateRepository taskTemplateRepository;
    private final DocumentTemplateRepository documentTemplateRepository;
    private final PhraseRepository phraseRepository;
    private final TipRepository tipRepository;
    private final OfficialSourceRepository officialSourceRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (visaTypeRepository.count() == 0) {
            Country japan = countryRepository.save(Country.create("JP", "일본"));
            loadOffices(japan);
            loadWorkingHoliday(japan);
            loadStudent(japan);
            log.info("Loaded visa rule data (working holiday, student)");
        }
        if (phraseRepository.count() == 0) {
            loadPhrases(templatesByTitle(WH));
            log.info("Loaded sample phrases");
        }
        if (tipRepository.count() == 0) {
            loadTips(templatesByTitle(WH), templatesByTitle(STUDENT));
            log.info("Loaded sample tips");
        }
        if (officialSourceRepository.count() == 0) {
            loadSources();
            log.info("Loaded official sources");
        }
        // 취업 비자는 코드로 존재 여부를 확인해, 이미 데이터가 있는 DB에도 한 번만 추가된다 (위 묶음들보다 뒤에 실행)
        if (visaTypeRepository.findByCode(WORK).isEmpty()) {
            countryRepository.findByCode("JP").ifPresent(this::loadEmployment);
        }
    }

    /**
     * AI Q&A 근거 문서. 실제 공식 페이지 주소를 쓰고, 본문은 docs/research/ 의 확인된 내용을 요약한 것이다.
     * AI가 이 본문만 근거로 답하므로 조사에서 확인되지 않은 내용은 쓰지 않는다.
     */
    private void loadSources() {
        VisaType wh = visaTypeRepository.findByCode(WH).orElse(null);
        VisaType student = visaTypeRepository.findByCode(STUDENT).orElse(null);

        source(null, "주한 일본대사관 비자 신청 안내", EMB_VISA_APPLICATION, "주한 일본대사관",
                "한국에서 일본 비자를 신청하려면 주민등록상 거주지에 따라 서울 대사관, 부산 총영사관, 제주 총영사관 중 한 곳에 신청합니다. "
                        + "비자 신청은 대사관이 지정한 대리 신청기관을 통해 접수하고 수령하는 방식으로 한정됩니다. "
                        + "한국 국적자의 비자 수수료는 무료이고, 서류에 문제가 없으면 접수 다음 날부터 5업무일 정도 걸립니다. "
                        + "심사 사정으로 외무성에 이송되면 수일에서 수개월이 더 걸릴 수 있습니다. "
                        + "제출한 서류는 돌려받을 수 없고 대사관에는 복사기가 없으므로 복사본은 미리 준비해야 합니다. "
                        + "재류자격인정증명서(COE)를 가진 중장기 체류자의 단수 비자는 대리 신청기관에서 받는 '비자 발급 통지서'를 공항에서 모바일로 보여 주는 전자비자로 발급될 수 있습니다. "
                        + "COE 없이 장기 체류 비자를 신청하는 것은 원칙적으로 접수되지 않습니다. 대사관 페이지는 2026-10-28에 갱신되어 있었습니다." + CHECKED_ON);

        source(wh, "주한 일본대사관 워킹홀리데이 사증 안내(제출자료)", EMB_WH_DOCUMENTS, "주한 일본대사관",
                "워킹홀리데이 비자의 제출서류 목록을 안내하는 대사관 페이지입니다. 이 페이지 원문은 조사 당시 열람하지 못해, "
                        + "아래 서류 목록은 재외동포청 워킹홀리데이 인포센터가 안내한 내용입니다(공식 원문 확인 필요). "
                        + "사증 신청서(사진은 6개월 이내 촬영), 일본어 또는 영어 이력서(과거 워킹홀리데이 신청 이력 전부 기재), 사유서와 계획서(각 A4 1장 이상), "
                        + "조사표(자필 서명), 기본증명서(상세), 주민등록초본, 재학 또는 졸업 증명서, 잔고증명서, 여권 사본, 출입국사실증명서, 서류 체크리스트가 있습니다. "
                        + "병역과 관련해서는 상황에 따라 증빙이 필요할 수 있으나 서류 종류는 확인하지 못했습니다. "
                        + "분기별 공지에서 추가 서류가 생길 수 있고, 불완전한 서류는 반려됩니다." + CHECKED_ON);

        source(wh, "재외동포청 워킹홀리데이 인포센터 — 일본 국가정보", WHIC_INFO, "재외동포청 워킹홀리데이 인포센터",
                "한국 국적자의 일본 워킹홀리데이 기본 조건을 정리한 페이지입니다. 한국에 거주하는 대한민국 국민으로 신청 시점에 만 18~25세이며, "
                        + "부득이한 사정이 인정되면 30세까지 가능합니다. 휴가가 주된 목적이고 취업은 허용되지만 인턴십은 대상이 아닙니다. 자녀는 동반할 수 없습니다. "
                        + "과거 발급 횟수가 0회 또는 1회여야 하며(최대 2회, 발급받고 쓰지 않은 것도 1회로 셉니다), 건강해야 하고 일본어 능력 또는 학습 의지가 있어야 합니다. "
                        + "쿼터는 연 10,000명이고 4개 분기로 나뉘어 접수합니다. 수수료는 없고 처리 기간은 약 1개월입니다. "
                        + "비자는 1회 입국용이며 입국 후 약 12개월 체류합니다. 자금은 약 280만 원 이상(귀국 항공권과 초기 생활비)이라고 안내하지만 대사관 공식 문구는 확인하지 못했습니다(공식 원문 확인 필요). "
                        + "보험 가입 요건과 배우자 관련 규정은 확인하지 못했습니다. 일본 내 체류 연장 가능 여부도 확인하지 못했습니다." + CHECKED_ON);

        source(wh, "재외동포청 워킹홀리데이 인포센터 — 2026년 일본 WH 신청기간 안내", WHIC_2026, "재외동포청 워킹홀리데이 인포센터",
                "2026년 일본 워킹홀리데이 접수 일정과 신청처 안내입니다. 1차 접수는 2026-01-19~01-23, 2차는 04-13~04-17, 3차는 07-13~07-17, 4차는 10-12~10-16입니다. "
                        + "3차 마감일은 자료에 따라 7/16, 7/17, 7/20로 달라 접수 전 공관 공지 확인이 필요합니다. "
                        + "결과 발표는 1차 2026-02-24, 2차 05-26, 3차 08-24, 4차 11-24로 안내됩니다(발표일은 국가정보 페이지 기준). "
                        + "2027년 접수 일정은 2026-12-09 기준으로 공지를 찾지 못했습니다. "
                        + "신청처는 주민등록 주소지 기준으로, 부산·대구·울산·경남·경북은 주부산 총영사관, 제주는 주제주 총영사관, 그 밖의 지역은 주한 일본대사관입니다. "
                        + "서울·부산 공관은 개인의 직접 접수나 우편 접수가 안 되고 대사관 지정 대리 신청기관을 거쳐야 합니다. 제주는 본인이 직접 신청하며 제출서류는 돌려받을 수 없습니다." + CHECKED_ON);

        source(student, "ISA 재류자격 「留学」(유학)", ISA_STUDENT, "일본 출입국재류관리청(ISA)",
                "유학 재류자격의 안내 페이지입니다. 재류기간은 법무대신이 개별로 정하며 4년 3개월 이내입니다. "
                        + "재류자격인정증명서(COE) 신청 서류는 신청서, 사진, 반신용 봉투와 교육기관 유형별 확인서·경비 지불서·장학금 증명 등이며 대부분 학교가 준비합니다. "
                        + "일본에서 발행하는 증명서는 발행일부터 3개월 이내여야 하고 외국어 서류에는 일본어 번역이 필요합니다. 제출한 서류는 돌려받을 수 없습니다. "
                        + "갱신 신청에는 신청서, 사진, 여권과 재류카드 제시, 체재비 지불에 관한 신고서, 장학금 증명서 등이 필요합니다. "
                        + "2026-06-14 이후 교부되는 재류카드는 1세 이상이면 신청 시 사진이 필요합니다." + CHECKED_ON);

        source(student, "ISA 「留学」 자격외활동허가(아르바이트)", ISA_STUDENT_WORK_PERMIT, "일본 출입국재류관리청(ISA)",
                "유학생이 아르바이트를 하려면 자격외활동허가가 필요합니다. 포괄허가를 받으면 1주 28시간 이내로 일할 수 있고, 교육기관의 장기 휴업 중에는 1일 8시간 이내입니다. "
                        + "포괄허가는 신청서만 제출하면 됩니다. 인턴십처럼 하려는 활동에 따라 개별허가를 받을 수도 있습니다. "
                        + "체류가 3개월을 넘는 경우 입국하는 공항에서 신청하거나 입국 후 출입국재류관리관서에서 신청합니다." + CHECKED_ON);

        source(null, "ISA 재류자격인정증명서(COE) 교부신청", ISA_COE, "일본 출입국재류관리청(ISA)",
                "COE는 일본으로 오는 외국인을 받아들이는 기관(학교·회사)의 직원 등이 일본의 출입국재류관리관서에 대신 신청합니다. 우편 제출은 안 되고 온라인 신청이 가능합니다. "
                        + "수수료는 없고 표준 처리 기간은 1~3개월이므로 입국 전에 받을 수 있게 여유 있게 신청하라고 안내합니다. "
                        + "COE의 유효기간은 교부일부터 3개월이며 이 안에 일본에 입국해야 합니다(비자 유효기간과는 별개입니다). "
                        + "2023-03-17부터 COE를 이메일로 받을 수 있고, 비자 신청 때 이메일을 보여 주거나 사본을 냅니다. 종이 COE는 입국을 취소하거나 사본을 낸 경우 원본 반납에 협조해 달라고 합니다. "
                        + "한국 국적자는 결핵 스크리닝 대상 국적에 해당하지 않는 것으로 보입니다." + CHECKED_ON);

        source(null, "ISA 체류기간 갱신허가 신청", ISA_RENEW, "일본 출입국재류관리청(ISA)",
                "재류기간 갱신은 일본 안의 출입국재류관리관서에서 신청합니다. 재류기간이 6개월 이상이면 만료 3개월 전부터 신청할 수 있고, 만료일 전에 해야 합니다. "
                        + "표준 처리 기간은 2주~1개월입니다. 창구 수수료는 2026-10-01 접수분부터 허가 기간별로 개정되어 3개월 이하 10,000엔, 1년 33,000엔 등이 되었고, 2026-09-30까지 접수분은 6,000엔이었습니다. "
                        + "접수는 평일 9~12시, 13~16시입니다. 재류기간이 6개월 미만일 때의 신청 시작 시점은 확인하지 못했습니다(공식 원문 확인 필요)." + CHECKED_ON);

        source(null, "ISA 신규 상륙 후 주거지 신고", ISA_ADDRESS, "일본 출입국재류관리청(ISA)",
                "중장기 체류자는 주거지를 정한 날부터 14일 이내에 시·구·정·촌 창구에서 주거지를 신고합니다. 수수료는 없고 재류카드(또는 '후일 교부'가 적힌 여권)를 가져갑니다. "
                        + "시구정촌에 이 신고를 하면 출입국재류관리청에 신고한 것으로 봅니다. 이사할 때도 새 주소로 옮긴 날부터 14일 이내에 신고합니다. "
                        + "신고를 하지 않으면 재류자격이 취소되거나 벌금이 부과될 수 있다는 설명은 원문을 직접 확인하지 못했습니다(공식 원문 확인 필요)." + CHECKED_ON);



        source(null, "일본연금기구 — 국민연금 가입(외국인)", JPS_ENROLL, "일본연금기구",
                "일본에 사는 20~59세는 국적과 관계없이 국민연금에 가입해야 합니다. 자영업·학생·무직 등 제1호 피보험자는 본인이 거주지 시·구청에서 자격을 얻은 뒤 14일 이내에 신청하고, 제2호(직장 가입)는 사업주가 신청합니다. "
                        + "의료 목적 체류나 장기 관광 등 일부 체류자격은 제1·3호 대상에서 제외됩니다." + CHECKED_ON);

        source(null, "일본연금기구 — 탈퇴일시금", JPS_LUMP_SUM, "일본연금기구",
                "일본 국적이 아닌 사람이 연금 보험료를 낸 뒤 일본을 떠나면 출국 후 2년 이내에 탈퇴일시금을 청구할 수 있습니다. "
                        + "6개월 이상 가입, 가입 기간 120개월 미만 등 세부 조건은 원문을 확인하지 못했습니다(공식 원문 확인 필요). "
                        + "2년의 기산점이 출국일인지 전출 신고일(주소 상실일)인지는 자료마다 달라 확인이 필요합니다. "
                        + "일시금에서는 20.42%가 원천징수되며, 세무서에 신청해 환급받을 수 있습니다(국세청 안내: " + NTA_LUMP_SUM + ")." + CHECKED_ON);

        source(null, "마이넘버 카드 종합 안내(영문)", MY_NUMBER, "일본 마이넘버 카드 종합 사이트",
                "2022-01-01 이후 해외에서 일본으로 전입한 사람에게는 개인번호 통지서와 함께 마이넘버 카드 신청서가 송부됩니다. QR코드(온라인) 또는 우편으로 신청합니다. "
                        + "신청 후 카드 제작에는 약 3주가 걸리고, 시·구·정·촌에서 교부 통지서를 보냅니다. 통지서가 전입 후 며칠 만에 오는지는 확인하지 못했습니다." + CHECKED_ON);

        source(null, "미나토구 생활 안내 — 전입·전출 신고", MINATO_MOVING, "도쿄도 미나토구",
                "전입 신고는 이사(입국) 후 14일 이내에 거주지 구청에 합니다. 해외에서 전입할 때는 여권과 재류카드를 가져갑니다. "
                        + "전출 신고는 이사 예정일의 약 2주 전부터 할 수 있습니다. 이 자료는 도쿄도 미나토구 기준(2024-03-28 갱신)이며, 지자체마다 절차가 다를 수 있어 거주할 지역의 안내를 확인해야 합니다." + CHECKED_ON);

        source(null, "미나토구 생활 안내 — 국민건강보험", MINATO_NHI, "도쿄도 미나토구",
                "직장 건강보험이 없는 체류자는 거주지 구청 국민건강보험 창구에서 가입하며, 자격을 얻은 날(전입일 등)부터 14일 이내에 신고합니다. 늦게 가입해도 자격 취득월로 거슬러 올라가 보험료를 냅니다. "
                        + "재류카드, 여권, 마이넘버 카드(또는 통지카드) 등을 가져갑니다. 도쿄도 미나토구 기준(2024-03-28 갱신)이며 지자체마다 다를 수 있습니다." + CHECKED_ON);
    }

    private void source(VisaType visaType, String title, String url, String publisher, String content) {
        officialSourceRepository.save(OfficialSource.create(visaType, title, url, publisher, content, RETRIEVED_ON));
    }

    /** 공관 관할은 공식 열거 기준(세종은 열거에 없어 어느 공관에도 넣지 않음), 주소·전화는 확인된 것이 없어 비워 둔다 */
    private void loadOffices(Country japan) {
        Office seoul = Office.create(japan, "주대한민국 일본국대사관", null, null, "https://www.kr.emb-japan.go.jp");
        seoul.changeJurisdictions(EnumSet.of(Region.SEOUL, Region.INCHEON, Region.DAEJEON, Region.GWANGJU,
                Region.GYEONGGI, Region.GANGWON, Region.CHUNGNAM, Region.CHUNGBUK, Region.JEONNAM, Region.JEONBUK));
        Office busan = Office.create(japan, "주부산 일본국총영사관", null, null, "https://www.busan.kr.emb-japan.go.jp");
        busan.changeJurisdictions(EnumSet.of(Region.BUSAN, Region.DAEGU, Region.ULSAN,
                Region.GYEONGNAM, Region.GYEONGBUK));
        Office jeju = Office.create(japan, "주제주 일본국총영사관", null, null, "https://www.jeju.kr.emb-japan.go.jp");
        jeju.changeJurisdictions(EnumSet.of(Region.JEJU));
        officeRepository.save(seoul);
        officeRepository.save(busan);
        officeRepository.save(jeju);
    }

    private void loadWorkingHoliday(Country japan) {
        VisaType wh = visaTypeRepository.save(VisaType.create(japan, WH, "워킹홀리데이",
                "일본에서 최대 1년간 관광과 취업을 함께 할 수 있는 비자", 1));
        Stage prepare = stage(wh, "신청 준비", 1);
        Stage apply = stage(wh, "비자 신청", 2);
        Stage depart = stage(wh, "출국 준비", 3);
        Stage settle = stage(wh, "현지 정착", 4);
        Stage leave = stage(wh, "귀국 준비", 5);

        // 접수 기간 (재외동포청 WHIC 공지 기준). 2027년 일정은 2026-12-09 기준 미공개라 넣지 않는다
        periodRepository.save(ApplicationPeriod.create(wh, 2026, 1, LocalDate.of(2026, 1, 19), LocalDate.of(2026, 1, 23),
                "결과 발표 2026-02-24. 출처: 재외동포청 워킹홀리데이 인포센터 공지."));
        periodRepository.save(ApplicationPeriod.create(wh, 2026, 2, LocalDate.of(2026, 4, 13), LocalDate.of(2026, 4, 17),
                "결과 발표 2026-05-26. 출처: 재외동포청 워킹홀리데이 인포센터 공지."));
        periodRepository.save(ApplicationPeriod.create(wh, 2026, 3, LocalDate.of(2026, 7, 13), LocalDate.of(2026, 7, 17),
                "마감일이 자료마다 7/16·7/17·7/20로 달라요(공관 공지 확인 필요). 결과 발표 2026-08-24."));
        periodRepository.save(ApplicationPeriod.create(wh, 2026, 4, LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 16),
                "결과 발표 2026-11-24. 2027년 일정은 아직 공지되지 않았어요."));

        TaskTemplate docs = task(wh, prepare, "비자 신청 서류 준비",
                "재외동포청 워킹홀리데이 인포센터가 안내하는 제출서류를 준비해요. 분기별 공지에서 추가 서류가 생길 수 있고 불완전한 서류는 반려되니, "
                        + "접수 전에 공관·재외동포청 공지를 꼭 확인하세요. 한국 국적자는 과거 워킹홀리데이 발급 횟수가 0~1회여야 해요(발급받고 쓰지 않은 것도 1회로 셉니다)."
                        + RECOMMENDED,
                BaseDateType.DEPARTURE, -90, 1, false, WHIC_INFO);
        doc(docs, "여권 사본", "외교부", null, null, ApplicantCondition.ALL, 1);
        doc(docs, "사증 신청서", "공관 양식", "대사관 양식에 작성해요. 사진은 3.5x4.5cm, 흰 배경이에요.", null, ApplicantCondition.ALL, 2);
        doc(docs, "증명사진", null, "신청서에 붙이는 사진은 6개월 이내에 촬영한 것이어야 해요(일수는 근사).", 180, ApplicantCondition.ALL, 3);
        doc(docs, "이력서", null, "일본어 또는 영어로 쓰고, 과거 워킹홀리데이 신청 이력을 모두 적어요.", null, ApplicantCondition.ALL, 4);
        doc(docs, "사유서", null, "일본어 또는 영어, A4 1장 이상, 본인이 작성해요.", null, ApplicantCondition.ALL, 5);
        doc(docs, "계획서", null, "일본어 또는 영어, A4 1장 이상, 본인이 작성해요.", null, ApplicantCondition.ALL, 6);
        doc(docs, "조사표", "공관 양식", "일본어 양식이고 자필 서명이 필요해요.", null, ApplicantCondition.ALL, 7);
        doc(docs, "기본증명서(상세)", "주민센터·대법원 전자가족관계등록", "발급 기한은 공식 원문 확인 필요.", null, ApplicantCondition.ALL, 8);
        doc(docs, "주민등록초본", "주민센터", "발급 기한은 공식 원문 확인 필요.", null, ApplicantCondition.ALL, 9);
        doc(docs, "재학·졸업증명서", "학교", "발급 기한은 공식 원문 확인 필요.", null, ApplicantCondition.ALL, 10);
        doc(docs, "잔고증명서", "은행", "필요 자금을 충족해야 해요. '최근 발행'이라고만 안내되어 정확한 일수는 공식 원문 확인 필요.", null, ApplicantCondition.ALL, 11);
        doc(docs, "출입국사실증명서", "출입국·외국인관서", "발급 기한은 공식 원문 확인 필요.", null, ApplicantCondition.ALL, 12);
        doc(docs, "병역 관련 증빙", "병무청 등",
                "병역 상황에 따라 필요할 수 있어요. 서류 이름과 대상은 공관에 확인이 필요해요.", null, ApplicantCondition.MILITARY_NOT_COMPLETED, 13);

        task(wh, apply, "지정 대리신청기관을 통해 접수 기간에 비자 신청",
                "서울·부산 공관은 개인의 직접 접수와 우편 접수가 안 되고, 대사관이 지정한 대리신청기관을 통해 접수 기간에 신청·수령해요(제주는 영사관에 직접 신청). "
                        + "신청처는 주민등록 주소지 기준이에요. 2026년에는 1차 1/19~1/23, 2차 4/13~4/17, 3차 7/13~7/17(마감일은 자료마다 달라 확인 필요), 4차 10/12~10/16에 접수했고, "
                        + "2027년 일정은 아직 공개되지 않았어요. 수수료는 없고 처리 기간은 약 1개월이에요. 출국 60일 전은 접수 기간과 별개의 권장 시점이에요."
                        + RECOMMENDED,
                BaseDateType.DEPARTURE, -60, 1, false, WHIC_2026);
        task(wh, apply, "비자 수령",
                "결과 발표 후 대리신청기관을 통해 수령해요(서울·부산). 비자는 1회 입국용이고 입국 후 약 12개월 체류해요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -30, 2, false, WHIC_INFO);
        task(wh, depart, "항공권 예약", "비자 결과와 출국 일정을 확인한 뒤 예약해요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -45, 1, false, null);
        task(wh, depart, "해외여행자보험 가입", "보험 가입이 공식 요건인지는 확인하지 못했어요. 출국 전에 가입해 두는 걸 권장해요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -14, 2, false, null);
        task(wh, depart, "현지에서 쓸 카드·현금 준비", "도착 직후 쓸 결제 수단을 준비해요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -7, 3, false, null);
        task(wh, settle, "재류카드 수령·확인",
                "중장기 체류자라 재류카드를 받아요. 나리타·하네다·간사이 등 주요 공항은 입국심사 때 발급하고, 그 외 공항은 여권에 '후일 교부'로 표시돼요(공식 원문 확인 필요).",
                null, null, 1, false, null);
        task(wh, settle, "휴대폰 개통", "통신사와 요금제에 따라 준비물이 달라요." + RECOMMENDED,
                BaseDateType.ENTRY, 7, 2, false, null);
        task(wh, settle, "전입신고",
                "주거지를 정한 날부터 14일 이내에 시·구·정·촌 창구에서 신고해요. 재류카드(또는 '후일 교부' 여권)를 가져가고, 이 신고로 출입국재류관리청 주거지 신고가 이루어진 것으로 봐요. "
                        + "이사할 때도 14일 이내에 신고해요.",
                BaseDateType.MOVE_IN, 14, 3, true, ISA_ADDRESS);
        task(wh, settle, "국민건강보험 가입",
                "직장 건강보험이 없다면 거주지 구청 국민건강보험 창구에서 자격을 얻은 날부터 14일 이내에 신고해요. 보험료는 지자체마다 달라요. "
                        + "3개월 초과 체류 조건은 공식 원문 확인 필요. 도쿄 미나토구·신주쿠구 안내 기준이라 거주 지역 안내를 확인하세요.",
                BaseDateType.MOVE_IN, 14, 4, true, MINATO_NHI);
        task(wh, settle, "국민연금 가입 (해당 시)",
                "20~59세 거주자는 국적과 관계없이 가입 의무가 있고, 제1호 피보험자는 거주지 시·구청에서 자격을 얻은 뒤 14일 이내에 신청해요. 회사에 다니면 사업주가 처리해요. "
                        + "일부 체류자격은 대상에서 제외돼요. 워킹홀리데이 체류자에게 어떻게 적용되는지는 공식 원문 확인 필요.",
                BaseDateType.MOVE_IN, 14, 5, true, JPS_ENROLL);
        task(wh, settle, "마이넘버 카드 신청",
                "해외에서 전입하면 개인번호 통지서와 신청서가 오고, QR코드(온라인) 또는 우편으로 신청해요. 신청 후 제작에 약 3주가 걸리고 시·구·정·촌에서 교부 통지서를 보내요. 공식 기한은 없어요.",
                null, null, 6, false, MY_NUMBER);
        task(wh, settle, "은행 계좌 개설", "은행·지점마다 필요한 서류가 달라요. 이 항목은 공식 안내를 확인하지 못했어요." + RECOMMENDED,
                BaseDateType.MOVE_IN, 30, 7, false, null);
        task(wh, leave, "전출신고",
                "이사 예정일의 약 2주 전부터 신고할 수 있어요(도쿄 미나토구 안내 기준). 출국 때도 같은 시기에 할 수 있는지는 공식 원문 확인 필요.",
                null, null, 1, false, MINATO_MOVING);
        task(wh, leave, "연금 탈퇴일시금 신청",
                "연금 보험료를 낸 외국 국적자는 출국 후 2년 이내에 탈퇴일시금을 청구할 수 있어요. 2년의 기산점(출국일인지 전출 신고일인지)과 6개월 이상 가입 등 세부 조건은 공식 원문 확인 필요. "
                        + "일시금에서 20.42%가 원천징수되고 세무서에 신청해 환급받을 수 있어요.",
                null, null, 2, false, JPS_LUMP_SUM);
    }

    /** 취업(기술·인문지식·국제업무). 입사일(START_DATE) 기준 할 일 포함 */
    private void loadEmployment(Country japan) {
        VisaType work = visaTypeRepository.save(VisaType.create(japan, WORK, "취업 (기술·인문지식·국제업무)",
                "일본 회사에 취업해 일하기 위한 비자(사무·IT·통번역 등)", 3));
        Stage confirm = stage(work, "취업 확정·COE 준비", 1);
        Stage apply = stage(work, "비자 신청", 2);
        Stage depart = stage(work, "출국 준비", 3);
        Stage settle = stage(work, "현지 정착", 4);
        Stage stay = stage(work, "체류 관리", 5);

        task(work, confirm, "내정·고용 조건 확인",
                "업무 내용이 이 재류자격에 해당하는지(이공계·인문계 지식이 필요한 업무 등), 학력·경력 증빙이 가능한지 회사와 확인해요. 급여 기준과 학력 요건의 세부 내용은 공식 원문 확인 필요.",
                null, null, 1, false, ISA_GIJINKOKU);
        task(work, confirm, "재류자격인정증명서(COE) 수령 — 회사 신청",
                "COE는 고용 기관(또는 대리인)이 일본의 출입국재류관리관서에 신청해요. 수수료는 없고 표준 처리 기간은 1~3개월이에요. "
                        + "유효기간은 교부일부터 3개월이라 이 안에 입국해야 해요. 이메일로 받는 전자 COE도 가능해요. 입사 60일 전은 이 일정을 맞추기 위한 권장 시점이에요."
                        + RECOMMENDED,
                BaseDateType.START_DATE, -60, 2, false, ISA_COE);

        TaskTemplate visaDocs = task(work, apply, "비자 신청",
                "COE를 받은 뒤 주민등록 거주지 관할 공관(서울 대사관·부산·제주 총영사관)에서 대리신청기관을 통해 신청해요. 한국 국적자는 수수료가 없어요. "
                        + "고용 계약 등 사안별 추가 서류가 요구될 수 있어요. 출국 30일 전은 권장 일정이에요."
                        + RECOMMENDED,
                BaseDateType.DEPARTURE, -30, 1, false, EMB_ZAIRYU);
        longStayDocs(visaDocs, "일본 출입국재류관리관서(회사 경유)");
        task(work, apply, "비자 수령", "비자 발급 통지서·비자를 대리신청기관을 통해 받아요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -14, 2, false, EMB_VISA_APPLICATION);

        task(work, depart, "항공권 예약", "COE 유효기간(교부 후 3개월) 안에 입국하는 일정으로 예약해요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -30, 1, false, null);
        task(work, depart, "해외여행자보험 가입", "출국 전에 가입해 두는 걸 권장해요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -7, 2, false, null);
        task(work, depart, "한국 주소·병역·세금 정리", "출국 전에 정리해 두면 좋은 항목이에요." + RECOMMENDED,
                BaseDateType.DEPARTURE, -14, 3, false, null);

        task(work, settle, "전입신고",
                "주거지를 정한 날부터 14일 이내에 시·구·정·촌 창구에서 신고해요. 재류카드를 가져가요.",
                BaseDateType.MOVE_IN, 14, 1, true, ISA_ADDRESS);
        task(work, settle, "재류카드 주소 기재 확인",
                "시·구·정·촌에 14일 이내 신고하면 별도의 출입국재류관리청 신고는 필요 없어요. 재류카드 뒷면에 새 주소가 기재됐는지 확인해요.",
                BaseDateType.MOVE_IN, 14, 2, true, ISA_ADDRESS);
        task(work, settle, "회사의 건강보험·후생연금 가입 확인(사업주 신고 5일 이내)",
                "건강보험·후생연금의 피보험자 자격취득 신고는 사업주가 사실 발생일부터 5일 이내에 제출해요. 본인이 신고하는 것이 아니라 회사가 처리했는지 확인하는 항목이에요. 국적은 관계없어요.",
                BaseDateType.START_DATE, 5, 3, true, NENKIN_ACQUIRE);
        task(work, settle, "급여 계좌 개설", "회사의 급여 지급 방식을 확인해요. 이 항목은 공식 안내를 확인하지 못했어요." + RECOMMENDED,
                BaseDateType.START_DATE, 7, 4, false, null);
        task(work, settle, "입사 첫날 준비", "첫날 가져갈 서류와 준비물을 회사에 확인해요." + RECOMMENDED,
                BaseDateType.START_DATE, 0, 5, false, null);

        task(work, stay, "재류기간 갱신 신청 시작",
                "재류기간이 6개월 이상이면 만료 3개월 전부터 갱신을 신청할 수 있어요. 이 날부터 신청이 가능하고 마감은 만료일 이전이에요. 표준 처리 기간은 2주~1개월이에요. "
                        + "취업 범위 밖의 일을 하면 갱신이 안 될 수 있어요.",
                BaseDateType.RESIDENCE_EXPIRY, -90, 1, true, ISA_RENEW);
        task(work, stay, "소속기관 변경 신고",
                "소속(계약) 기관이 바뀌거나 계약이 끝나는 사유가 생긴 날부터 14일 이내에 본인이 신고해요(전자 신고 가능). 기준일이 되는 날짜가 VisaMate에 없어 기한 계산은 하지 않아요.",
                null, null, 2, false, ISA_ORG_REPORT);

        Map<String, TaskTemplate> t = templatesByTitle(WORK);
        tip(t.get("내정·고용 조건 확인"), "근무 조건은 서면으로 남겨 두세요",
                "업무 내용, 근무지, 급여 조건 등은 회사에서 받은 문서로 보관해 두면 이후 절차에서 확인하기 편해요.", 1);
        tip(t.get("재류자격인정증명서(COE) 수령 — 회사 신청"), "회사 담당자와 일정을 공유하세요",
                "COE는 보통 회사 쪽에서 준비하는 절차라, 진행 상황과 예상 일정을 담당자에게 틈틈이 물어보면 좋아요.", 1);
        tip(t.get("입사 첫날 준비"), "첫날 준비물을 미리 물어보세요",
                "입사 첫날 가져갈 서류나 준비물이 있는지 담당자에게 미리 확인해 두면 당황하지 않아요.", 1);


        source(work, "ISA 재류자격 「技術・人文知識・国際業務」", ISA_GIJINKOKU, "일본 출입국재류관리청(ISA)",
                "일본 공사 기관과의 계약에 따라 이공계·인문계 분야의 기술·지식이 필요한 업무나 외국 문화 기반의 사고가 필요한 업무(통역, 디자인, 민간 어학 교사, 마케팅 등)를 하는 사람의 재류자격입니다. "
                        + "재류기간은 5년, 3년, 1년, 3개월 중 하나입니다. 학력이나 경력을 증명하는 졸업증명서 또는 재직증명서가 필요하며, 외국 문화 기반 업무(번역·통역·어학 지도 제외)는 관련 실무경력 3년 이상을 증명해야 합니다. "
                        + "고용 기관은 카테고리 1~4로 나뉘고 근로조건 명시서, 등기사항증명서, 사업 내용 자료, 결산서 등을 냅니다. 파견 형태로 일하면 별도 서약서와 파견계약 서류가 필요합니다. "
                        + "2026-04-15 이후 신청분부터 카테고리 3·4 기관은 소속기관 대표자 신고서가 추가되고, 대인 업무가 중심이면 CEFR B2 상당의 언어능력 증빙이 필요합니다. "
                        + "급여가 일본인과 동등 이상이어야 한다는 기준과 학력 요건의 세부 내용은 확인하지 못했습니다(공식 원문 확인 필요)." + CHECKED_ON);

        source(work, "ISA 소속(계약)기관 신고", ISA_ORG_REPORT, "일본 출입국재류관리청(ISA)",
                "취업 관련 재류자격으로 일하는 사람은 소속(계약) 기관이 바뀌거나 계약이 끝나는 사유가 생긴 날부터 14일 이내에 본인이 신고해야 합니다. 전자 신고도 가능합니다. "
                        + "성명 등 재류카드에 적힌 주거지 외 사항이 바뀌었을 때도 변경일부터 14일 이내에 신고합니다." + CHECKED_ON);

        source(work, "일본연금기구 — 취업 시 피보험자 자격 취득 절차", NENKIN_ACQUIRE, "일본연금기구",
                "건강보험·후생연금이 적용되는 사업소에서 일하게 되면 사업주가 '피보험자 자격취득 신고'를 자격을 얻은 사실이 생긴 날부터 5일 이내에 제출합니다. 국적과 관계없이 같습니다. "
                        + "이 신고는 본인이 아니라 사업주의 의무이므로, 본인은 입사 후 회사가 가입 처리를 했는지 확인하면 됩니다. 페이지는 2026-10-06에 갱신되어 있었습니다." + CHECKED_ON);

        log.info("Loaded employment visa data");
    }

    private void loadStudent(Country japan) {
        VisaType student = visaTypeRepository.save(VisaType.create(japan, STUDENT, "유학",
                "일본의 대학·전문학교·어학교에서 공부하기 위한 비자", 2));
        Stage prepare = stage(student, "입학·COE 준비", 1);
        Stage apply = stage(student, "비자 신청", 2);
        Stage settle = stage(student, "현지 정착", 3);
        Stage stay = stage(student, "체류 관리", 4);

        task(student, prepare, "학교 입학 허가 확인",
                "합격한 학교가 COE 신청을 진행해요. 학교가 쓰는 각종 확인서와 경비 지불서·장학금 증명 같은 서류는 본인이 작성하지 않고 학교가 준비해요.",
                null, null, 1, false, ISA_STUDENT);
        task(student, prepare, "재류자격인정증명서(COE) 수령",
                "학교(직원 등 대리인)가 일본의 출입국재류관리관서에 COE를 신청하고, 교부되면 학생에게 보내요. 수수료는 없고 표준 처리 기간은 1~3개월이에요. "
                        + "유효기간은 교부일부터 3개월이라 이 안에 입국해야 해요. 이메일로 받는 전자 COE도 가능해요. 학교별 실제 교부 일정은 학교에 확인하세요.",
                null, null, 2, false, ISA_COE);

        TaskTemplate visaDocs = task(student, apply, "비자 신청",
                "COE를 받은 뒤 주민등록 거주지 관할 공관(서울 대사관·부산·제주 총영사관)에서 대사관이 지정한 대리신청기관을 통해 신청해요. COE 없이는 원칙적으로 접수되지 않아요. "
                        + "한국 국적자는 수수료가 없고, 서류에 문제가 없으면 접수 다음 날부터 5업무일 정도 걸려요. 출국 30일 전은 권장 일정이에요."
                        + RECOMMENDED,
                BaseDateType.DEPARTURE, -30, 1, false, EMB_VISA_APPLICATION);
        longStayDocs(visaDocs, "학교 경유(일본 출입국재류관리관서)");

        task(student, settle, "재류카드 수령·확인",
                "3개월을 넘게 체류하면 재류카드를 받아요. 신치토세·나리타·하네다·주부·간사이·고베·히로시마·후쿠오카 공항은 입국 때 교부하고, 그 외 공항은 여권에 '후일 교부'로 적혀요.",
                null, null, 1, false, "https://www.studyinjapan.go.jp/ko/planning/immigration-procedures/");
        task(student, settle, "전입신고",
                "주거지를 정한 날부터 14일 이내에 시·구·정·촌 창구에서 신고해요. 재류카드(또는 '후일 교부' 여권)를 가져가고, 이 신고로 출입국재류관리청 주거지 신고가 이루어진 것으로 봐요.",
                BaseDateType.MOVE_IN, 14, 2, true, ISA_ADDRESS);
        task(student, settle, "국민건강보험 가입",
                "3개월 이상 체류하는 외국인은 가입 의무가 있고, 주민등록 후 시·구·정·촌에서 수속해요. 본인부담은 30%예요. "
                        + "신고 기한 14일은 도쿄 미나토구 안내 기준이라 거주 지역 안내를 확인하세요.",
                BaseDateType.MOVE_IN, 14, 3, true, MINATO_NHI);
        task(student, settle, "국민연금 가입 (20~59세)",
                "20~59세 거주자는 국적과 관계없이 가입 의무가 있고, 학생 등 제1호 피보험자는 거주지 시·구청에서 자격을 얻은 뒤 14일 이내에 신청해요.",
                BaseDateType.MOVE_IN, 14, 4, true, JPS_ENROLL);
        task(student, settle, "자격외활동허가 신청 (아르바이트 시)",
                "아르바이트를 하려면 자격외활동허가가 필요해요. 포괄허가를 받으면 1주 28시간 이내(교육기관의 장기 휴업 중에는 1일 8시간 이내)로 일할 수 있고 신청서만 제출하면 돼요. "
                        + "체류가 3개월을 넘으면 입국 공항에서 신청하거나 입국 후 출입국재류관리관서에서 신청해요. 인턴십처럼 활동에 따라 개별허가도 있어요. 공식 기한은 없어요.",
                null, null, 5, false, ISA_STUDENT_WORK_PERMIT);
        task(student, stay, "재류기간 갱신 신청 시작",
                "재류기간이 6개월 이상이면 만료 3개월 전부터 갱신을 신청할 수 있어요. 이 날부터 신청이 가능하고 마감은 만료일 이전이에요. 표준 처리 기간은 2주~1개월이에요. "
                        + "6개월 미만 재류기간의 신청 시작 시점은 공식 원문 확인 필요.",
                BaseDateType.RESIDENCE_EXPIRY, -90, 1, true, ISA_RENEW);
    }

    /** 유학·취업 공통: 대사관 '장기체재 목적, COE 교부 시' 기본서류 */
    private void longStayDocs(TaskTemplate task, String coeIssuer) {
        doc(task, "비자 신청서", "공관 양식", "대사관 양식에 본인 서명이 필요해요.", null, ApplicantCondition.ALL, 1);
        doc(task, "여권", "외교부", "잔여 유효기간 규정은 따로 없지만 체류 예정 기간보다 길게 권장돼요.", null, ApplicantCondition.ALL, 2);
        doc(task, "증명사진", null, "3.5x4.5cm, 신청일 기준 6개월 이내에 촬영한 사진(일수는 근사).", 180, ApplicantCondition.ALL, 3);
        doc(task, "주민등록 서류", "주민센터",
                "주민등록증 양면 사본, 주민등록등본, 초본 중 하나(한자 이름·거주지 확인용). 등·초본은 발행 3개월 이내(일수는 근사).",
                90, ApplicantCondition.ALL, 4);
        doc(task, "재류자격인정증명서(COE)", coeIssuer,
                "원본 또는 사본(전자 COE는 이메일을 보여 주거나 사본 제출). 교부일부터 3개월 이내(일수는 근사).",
                90, ApplicantCondition.ALL, 5);
    }

    /**
     * 상황별 표현. 같은 할 일이 워홀·유학 양쪽에 있어도 표현은 복제하지 않고,
     * 대표 템플릿(워홀)에만 연결한다. 다른 비자에서는 카테고리로 찾는다.
     * reading은 외래어까지 모두 히라가나로 적는다.
     */
    private void loadPhrases(Map<String, TaskTemplate> wh) {
        TaskTemplate moveIn = wh.get("전입신고");
        TaskTemplate insurance = wh.get("국민건강보험 가입");
        TaskTemplate bank = wh.get("은행 계좌 개설");
        TaskTemplate phone = wh.get("휴대폰 개통");

        PhraseCategory c = PhraseCategory.CITY_HALL;
        phrase(c, moveIn, "구청 창구에서 전입신고를 하고 싶을 때",
                "전입신고를 하고 싶은데, 어느 창구로 가면 되나요?",
                "転入届を出したいのですが、どちらの窓口に行けばいいですか。",
                "てんにゅうとどけをだしたいのですが、どちらのまどぐちにいけばいいですか。", 1);
        phrase(c, moveIn, "창구에서 신분증을 내밀 때",
                "재류카드와 여권을 가져왔어요.",
                "在留カードとパスポートを持ってきました。",
                "ざいりゅうかーどとぱすぽーとをもってきました。", 2);
        phrase(c, moveIn, "신고서 작성 방법을 모를 때",
                "이 서류 작성 방법을 알려 주시겠어요?",
                "この書類の書き方を教えていただけますか。",
                "このしょるいのかきかたをおしえていただけますか。", 3);
        phrase(c, moveIn, "구청에서 마이넘버카드를 신청하고 싶을 때",
                "마이넘버카드 신청 방법을 알려 주시겠어요?",
                "マイナンバーカードの申請方法を教えていただけますか。",
                "まいなんばーかーどのしんせいほうほうをおしえていただけますか。", 4);
        phrase(c, insurance, "국민건강보험 창구에서 가입을 요청할 때",
                "국민건강보험에 가입하고 싶은데요.",
                "国民健康保険に加入したいのですが。",
                "こくみんけんこうほけんにかにゅうしたいのですが。", 5);
        phrase(c, insurance, "보험료 내는 방법을 물어볼 때",
                "보험료 납부 방법을 알려 주세요.",
                "保険料の支払い方法を教えてください。",
                "ほけんりょうのしはらいほうほうをおしえてください。", 6);
        phrase(c, null, "직원의 설명을 잘 못 알아들었을 때",
                "죄송한데, 한 번 더 천천히 말씀해 주시겠어요?",
                "すみません、もう一度ゆっくり言っていただけますか。",
                "すみません、もういちどゆっくりいっていただけますか。", 7);

        c = PhraseCategory.BANK;
        phrase(c, bank, "은행 창구에서 계좌를 만들고 싶을 때",
                "계좌를 개설하고 싶은데요.",
                "口座を開設したいのですが。",
                "こうざをかいせつしたいのですが。", 1);
        phrase(c, bank, "외국인도 계좌를 만들 수 있는지 물어볼 때",
                "재류카드로 계좌를 만들 수 있나요?",
                "在留カードで口座は作れますか。",
                "ざいりゅうかーどでこうざはつくれますか。", 2);
        phrase(c, bank, "도장(인감)이 없을 때",
                "도장이 없는데, 서명으로도 괜찮나요?",
                "印鑑がないのですが、サインでも大丈夫ですか。",
                "いんかんがないのですが、さいんでもだいじょうぶですか。", 3);
        phrase(c, bank, "현금카드를 언제 받는지 물어볼 때",
                "현금카드는 언제 도착하나요?",
                "キャッシュカードはいつ届きますか。",
                "きゃっしゅかーどはいつとどきますか。", 4);

        c = PhraseCategory.PHONE;
        phrase(c, phone, "휴대폰 매장에서 개통을 요청할 때",
                "휴대폰을 개통하고 싶은데요.",
                "携帯電話を契約したいのですが。",
                "けいたいでんわをけいやくしたいのですが。", 1);
        phrase(c, phone, "가져온 휴대폰에 유심만 쓰고 싶을 때",
                "유심만 계약할 수 있나요?",
                "SIMカードだけの契約はできますか。",
                "しむかーどだけのけいやくはできますか。", 2);
        phrase(c, phone, "요금제를 고를 때",
                "가장 저렴한 요금제는 어떤 건가요?",
                "一番安いプランはどれですか。",
                "いちばんやすいぷらんはどれですか。", 3);

        c = PhraseCategory.HOUSING;
        phrase(c, null, "부동산에서 원하는 조건을 말할 때",
                "이 근처에서 월세 5만 엔 이하인 방을 찾고 있어요.",
                "この辺りで家賃5万円以下の部屋を探しています。",
                "このあたりでやちんごまんえんいかのへやをさがしています。", 1);
        phrase(c, null, "외국인도 계약할 수 있는지 물어볼 때",
                "외국인도 빌릴 수 있나요?",
                "外国人でも借りられますか。",
                "がいこくじんでもかりられますか。", 2);
        phrase(c, null, "계약 전에 방을 직접 보고 싶을 때",
                "방을 직접 볼 수 있나요?",
                "内見はできますか。",
                "ないけんはできますか。", 3);
        phrase(c, null, "입주할 때 드는 비용을 물어볼 때",
                "초기 비용은 전부 해서 얼마 정도 드나요?",
                "初期費用は全部でいくらぐらいかかりますか。",
                "しょきひようはぜんぶでいくらぐらいかかりますか。", 4);

        c = PhraseCategory.JOB;
        phrase(c, null, "구인 공고를 보고 가게에 전화할 때",
                "구인 공고를 보고 전화드렸어요. 아르바이트 아직 모집하시나요?",
                "求人を見てお電話しました。アルバイトの募集はまだしていますか。",
                "きゅうじんをみておでんわしました。あるばいとのぼしゅうはまだしていますか。", 1);
        phrase(c, null, "면접 날짜를 바꾸고 싶을 때",
                "면접 일정을 조정해 주실 수 있나요?",
                "面接の日程を調整していただけますか。",
                "めんせつのにっていをちょうせいしていただけますか。", 2);
        phrase(c, null, "면접에서 근무 희망 일수를 말할 때",
                "일주일에 3일 정도 일하고 싶어요.",
                "週に3日くらい働きたいです。",
                "しゅうにみっかくらいはたらきたいです。", 3);
        phrase(c, null, "면접이 끝나고 인사할 때",
                "오늘 시간 내 주셔서 감사했습니다.",
                "本日はお時間をいただき、ありがとうございました。",
                "ほんじつはおじかんをいただき、ありがとうございました。", 4);

        c = PhraseCategory.HOSPITAL;
        phrase(c, null, "처음 가는 병원 접수처에서",
                "처음 왔는데, 진료받을 수 있나요?",
                "初めてなのですが、受診できますか。",
                "はじめてなのですが、じゅしんできますか。", 1);
        phrase(c, null, "진찰실에서 증상을 설명할 때",
                "어제부터 열이 나고 목이 아파요.",
                "昨日から熱があって、喉が痛いです。",
                "きのうからねつがあって、のどがいたいです。", 2);
        phrase(c, null, "약 알레르기를 미리 알릴 때",
                "약 알레르기가 있어요.",
                "薬にアレルギーがあります。",
                "くすりにあれるぎーがあります。", 3);
        phrase(c, null, "일본어 설명이 어려울 때",
                "한국어나 영어를 하실 수 있는 분이 계신가요?",
                "韓国語か英語が話せる方はいらっしゃいますか。",
                "かんこくごかえいごがはなせるかたはいらっしゃいますか。", 4);

        c = PhraseCategory.DAILY;
        phrase(c, null, "길에서 역 위치를 물어볼 때",
                "실례지만, 역은 어느 쪽인가요?",
                "すみません、駅はどちらですか。",
                "すみません、えきはどちらですか。", 1);
        phrase(c, null, "편의점 계산대에서 봉투가 필요 없을 때",
                "봉투는 괜찮아요.",
                "袋は大丈夫です。",
                "ふくろはだいじょうぶです。", 2);
        phrase(c, null, "편의점에서 도시락을 데워 달라고 할 때",
                "데워 주시겠어요?",
                "温めていただけますか。",
                "あたためていただけますか。", 3);
        phrase(c, null, "가게에서 카드 결제가 되는지 물어볼 때",
                "카드로 결제할 수 있나요?",
                "カードで払えますか。",
                "かーどではらえますか。", 4);
    }

    /** 할 일별 꿀팁. 공식 규정·숫자·기한은 단정하지 않는다. 템플릿이 없으면(규칙 데이터가 바뀐 DB) 건너뛴다 */
    private void loadTips(Map<String, TaskTemplate> wh, Map<String, TaskTemplate> student) {
        tip(wh.get("비자 신청 서류 준비"), "복사본도 함께 준비해 두세요",
                "원본 외에 복사본을 한 부씩 만들어 두면 공관이나 현지에서 다시 필요할 때 편해요.", 1);
        tip(wh.get("비자 신청 서류 준비"), "이유서·계획서는 초안부터",
                "이유서와 계획서는 한 번에 완성하기 어려우니 며칠 여유를 두고 초안을 써 두는 게 좋아요.", 2);
        tip(wh.get("지정 대리신청기관을 통해 접수 기간에 비자 신청"), "방문 전에 공지를 확인하세요",
                "접수 시간이나 준비물 안내가 바뀔 수 있으니 방문 전에 공관 공식 홈페이지 공지를 확인하세요.", 1);
        tip(wh.get("항공권 예약"), "변경·환불 조건을 확인하세요",
                "비자 결과가 나오기 전에 예약한다면 날짜 변경·환불 조건을 꼼꼼히 확인해 두는 게 안전해요.", 1);
        tip(wh.get("휴대폰 개통"), "준비물을 미리 확인하세요",
                "통신사나 요금제에 따라 주소 확인이나 결제 수단을 요구하기도 하니, 가기 전에 준비물을 확인해 보세요.", 1);
        tip(wh.get("전입신고"), "여권·재류카드를 꼭 챙기세요",
                "창구에 가기 전에 여권과 재류카드를 꼭 챙겨 가세요. 새 주소를 메모해 가면 서류 작성이 편해요.", 1);
        tip(wh.get("전입신고"), "오전 일찍 방문하면 편해요",
                "창구 대기가 길 수 있으니 오전 일찍 방문하는 게 편해요. 같은 날 처리할 수 있는 다른 신청도 함께 물어보세요.", 2);
        tip(wh.get("국민건강보험 가입"), "전입신고 때 함께 물어보세요",
                "같은 건물에서 처리하는 경우가 많으니, 전입신고하는 날 함께 물어보면 발걸음을 줄일 수 있어요.", 1);
        tip(wh.get("은행 계좌 개설"), "은행마다 조건이 달라요",
                "은행·지점마다 필요한 서류나 조건이 다를 수 있으니, 방문 전에 홈페이지나 전화로 확인해 보세요.", 1);
        tip(wh.get("은행 계좌 개설"), "휴대폰·주소를 먼저 준비하면 수월해요",
                "연락처와 주소를 물어보는 경우가 많아서, 휴대폰 개통과 전입신고를 먼저 해 두면 진행이 수월해요.", 2);
        tip(student.get("자격외활동허가 신청 (아르바이트 시)"), "일을 시작하기 전에 확인하세요",
                "아르바이트를 시작하기 전에 허가가 필요한지 먼저 확인하고, 모르는 점은 학교 유학생 담당 창구에 물어보세요.", 1);
        tip(student.get("재류기간 갱신 신청 시작"), "서류는 여유 있게 미리",
                "기간이 임박하면 마음이 급해지니, 필요한 서류를 여유 있게 미리 확인해 두세요.", 1);
    }

    private Map<String, TaskTemplate> templatesByTitle(String visaCode) {
        return visaTypeRepository.findByCode(visaCode)
                .map(visaType -> taskTemplateRepository.findActiveByVisaTypeId(visaType.getId()).stream()
                        .collect(Collectors.toMap(TaskTemplate::getTitle, Function.identity(), (a, b) -> a)))
                .orElse(Map.of());
    }

    private void phrase(PhraseCategory category, TaskTemplate taskTemplate, String situation,
                        String korean, String japanese, String reading, int order) {
        phraseRepository.save(Phrase.create(category, taskTemplate, situation, korean, japanese, reading, order));
    }

    private void tip(TaskTemplate taskTemplate, String title, String content, int order) {
        if (taskTemplate == null) {
            return;
        }
        tipRepository.save(Tip.create(taskTemplate, title, content + SAMPLE_SUFFIX, order));
    }

    private Stage stage(VisaType visaType, String name, int order) {
        return stageRepository.save(Stage.create(visaType, name, order));
    }

    private TaskTemplate task(VisaType visaType, Stage stage, String title, String description,
                              BaseDateType baseDateType, Integer offsetDays, int order,
                              boolean dueRuleOfficial, String sourceUrl) {
        return taskTemplateRepository.save(TaskTemplate.create(visaType, stage, title, description,
                baseDateType, offsetDays, order, dueRuleOfficial, sourceUrl));
    }

    private void doc(TaskTemplate task, String name, String issuer, String description, Integer validityDays,
                     ApplicantCondition condition, int order) {
        documentTemplateRepository.save(
                DocumentTemplate.create(task, name, description, issuer, validityDays, condition, true, order));
    }
}
