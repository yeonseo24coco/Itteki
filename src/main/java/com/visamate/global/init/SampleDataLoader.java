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
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Country;
import com.visamate.visa.entity.Office;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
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
 * 로컬 개발용 샘플 규칙 데이터 (워킹홀리데이, 유학) + 상황별 일본어 표현 + 할 일별 꿀팁
 * + AI Q&A 근거 문서(OfficialSource, 제목 [샘플], url은 example.com).
 *
 * ⚠ 할 일 기한(offset)·서류 목록·공관 관할은 화면과 로직 확인용 예시다. 실제 서비스 전에
 * 대사관·출입국재류관리청 등 공식 출처로 검증한 데이터로 교체해야 한다 (마일스톤 M2).
 *
 * 꿀팁은 공식 규정·숫자·기한을 단정하지 않는 일반 조언만 담고, 끝에 [샘플]을 붙인다.
 *
 * 데이터 묶음(비자 규칙 / 표현 / 꿀팁)마다 이미 있으면 건너뛰므로 MySQL에서 여러 번 실행해도 중복되지 않는다.
 * 표현·꿀팁은 할 일 템플릿을 (비자 코드, 제목)으로 찾아 연결하므로, 비자 규칙이 먼저 들어간 DB에도 나중에 추가된다.
 */
@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class SampleDataLoader implements ApplicationRunner {

    private static final String SAMPLE_NOTE = "[샘플] 공식 출처 확인 전 예시 데이터입니다.";
    private static final String SAMPLE_SUFFIX = " [샘플]";
    private static final String WH = "JP_WORKING_HOLIDAY";
    private static final String STUDENT = "JP_STUDENT";

    private final CountryRepository countryRepository;
    private final VisaTypeRepository visaTypeRepository;
    private final StageRepository stageRepository;
    private final OfficeRepository officeRepository;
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
            log.info("Loaded sample visa data (working holiday, student)");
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
            log.info("Loaded sample official sources");
        }
    }

    /**
     * AI Q&A 근거 문서 샘플. 실제 기관 문서가 아니며 url도 example.com이다.
     * 본문은 공식 확인 전 예시임을 밝힌 일반 안내만 담고, 구체적인 수치·규정은 단정하지 않는다.
     */
    private void loadSources() {
        VisaType wh = visaTypeRepository.findByCode(WH).orElse(null);
        VisaType student = visaTypeRepository.findByCode(STUDENT).orElse(null);
        LocalDate retrievedOn = LocalDate.of(2026, 12, 1);
        String prefix = "※ 공식 확인 전 예시 문서입니다. 실제 신청 전에는 대사관·출입국재류관리청 등 공식 기관의 최신 안내를 확인하세요.\n";

        source(wh, "[샘플] 워킹홀리데이 비자 신청 개요", "https://example.com/sample/working-holiday-overview",
                prefix + "워킹홀리데이 비자는 관광을 주된 목적으로 하면서 체류 비용을 보충하기 위한 취업을 함께 할 수 있는 비자입니다. "
                        + "신청 자격(나이, 국적, 과거 발급 이력 등)과 모집 시기는 해마다 공관 안내에서 정해지므로 반드시 최신 공지를 확인합니다. "
                        + "신청은 일반적으로 거주지를 관할하는 공관에서 하며, 신청서와 함께 이유서·계획서·이력서·잔고 증명 등의 서류를 냅니다. "
                        + "서류의 세부 양식과 제출 방법은 공관마다 다를 수 있습니다.", retrievedOn);
        source(wh, "[샘플] 워킹홀리데이 이유서·계획서 작성 안내", "https://example.com/sample/working-holiday-letters",
                prefix + "이유서에는 일본 워킹홀리데이를 선택한 동기와 체류를 통해 얻고 싶은 것을 씁니다. "
                        + "계획서에는 체류 기간 동안의 활동 계획(관광, 어학, 취업 등)을 시기별로 정리해 씁니다. "
                        + "작성 언어, 분량, 양식은 공관 안내를 따릅니다. 내용은 본인의 상황에 맞게 구체적으로 쓰는 것이 좋습니다.", retrievedOn);
        source(student, "[샘플] 유학 비자와 재류자격인정증명서(COE) 안내", "https://example.com/sample/student-coe",
                prefix + "유학 비자는 일본의 교육기관에서 공부하기 위한 비자입니다. "
                        + "일반적으로 입학 예정 학교가 일본 출입국재류관리청에 재류자격인정증명서(COE)를 신청하고, 발급된 COE를 받아 공관에 비자를 신청합니다. "
                        + "필요 서류와 처리 기간은 학교와 공관 안내를 확인합니다.", retrievedOn);
        source(null, "[샘플] 일본 입국 후 거주지 신고 안내", "https://example.com/sample/residence-registration",
                prefix + "중장기 체류자는 일본에서 거주지를 정한 뒤 거주지 시·구·정·촌 관청에 전입 신고를 합니다. "
                        + "신고 기한과 필요한 서류는 관청 안내를 확인합니다. 재류카드를 지참하는 것이 일반적입니다. "
                        + "전입 신고와 함께 국민건강보험·국민연금 관련 안내를 받는 경우가 많습니다.", retrievedOn);
        source(null, "[샘플] 비자 신청 서류 준비 공통 안내", "https://example.com/sample/common-documents",
                prefix + "여권은 신청과 체류 기간 동안 유효해야 하므로 유효기간을 미리 확인합니다. "
                        + "증명사진 규격, 서류 발급일 기준 등은 공관 안내를 따릅니다. "
                        + "발급일이 오래된 서류는 다시 발급받아야 할 수 있으므로 신청 일정에 맞춰 준비합니다.", retrievedOn);
    }

    private void source(VisaType visaType, String title, String url, String content, LocalDate retrievedOn) {
        officialSourceRepository.save(OfficialSource.create(visaType, title, url, "[샘플] VisaMate 예시", content, retrievedOn));
    }

    private void loadOffices(Country japan) {
        Office seoul = Office.create(japan, "주대한민국 일본국대사관", null, null, null);
        seoul.changeJurisdictions(EnumSet.of(Region.SEOUL, Region.INCHEON, Region.GYEONGGI, Region.GANGWON,
                Region.CHUNGBUK, Region.CHUNGNAM, Region.DAEJEON, Region.SEJONG, Region.JEONBUK,
                Region.JEONNAM, Region.GWANGJU));
        Office busan = Office.create(japan, "주부산 일본국총영사관", null, null, null);
        busan.changeJurisdictions(EnumSet.of(Region.BUSAN, Region.ULSAN, Region.DAEGU,
                Region.GYEONGBUK, Region.GYEONGNAM));
        Office jeju = Office.create(japan, "주제주 일본국총영사관", null, null, null);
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

        TaskTemplate docs = task(wh, prepare, "비자 신청 서류 준비", BaseDateType.DEPARTURE, -90, 1);
        doc(docs, "여권", "외교부", ApplicantCondition.ALL, 1);
        doc(docs, "비자 신청서", "공관", ApplicantCondition.ALL, 2);
        doc(docs, "증명사진", null, ApplicantCondition.ALL, 3);
        doc(docs, "이력서", null, ApplicantCondition.ALL, 4);
        doc(docs, "이유서", null, ApplicantCondition.ALL, 5);
        doc(docs, "계획서", null, ApplicantCondition.ALL, 6);
        // 유효기간 경고 화면 확인용 [샘플] 값 (공식 값 아님)
        doc(docs, "잔고증명서", "은행", 30, ApplicantCondition.ALL, 7);
        doc(docs, "국외여행허가서", "병무청", ApplicantCondition.MILITARY_NOT_COMPLETED, 8);

        task(wh, apply, "관할 공관에 비자 신청", BaseDateType.DEPARTURE, -60, 1);
        task(wh, apply, "비자 수령", BaseDateType.DEPARTURE, -30, 2);
        task(wh, depart, "항공권 예약", BaseDateType.DEPARTURE, -45, 1);
        task(wh, depart, "해외여행자보험 가입", BaseDateType.DEPARTURE, -14, 2);
        task(wh, depart, "현지에서 쓸 카드·현금 준비", BaseDateType.DEPARTURE, -7, 3);
        task(wh, settle, "휴대폰 개통", BaseDateType.ENTRY, 7, 1);
        task(wh, settle, "전입신고", BaseDateType.MOVE_IN, 14, 2);
        task(wh, settle, "국민건강보험 가입", BaseDateType.MOVE_IN, 14, 3);
        task(wh, settle, "은행 계좌 개설", BaseDateType.MOVE_IN, 30, 4);
        task(wh, leave, "전출신고", null, null, 1);
        task(wh, leave, "연금 탈퇴일시금 신청", null, null, 2);
    }

    private void loadStudent(Country japan) {
        VisaType student = visaTypeRepository.save(VisaType.create(japan, STUDENT, "유학",
                "일본의 대학·전문학교·어학교에서 공부하기 위한 비자", 2));
        Stage prepare = stage(student, "입학·COE 준비", 1);
        Stage apply = stage(student, "비자 신청", 2);
        Stage settle = stage(student, "현지 정착", 3);
        Stage stay = stage(student, "체류 관리", 4);

        task(student, prepare, "학교 입학 허가 확인", null, null, 1);
        task(student, prepare, "재류자격인정증명서(COE) 수령", null, null, 2);

        TaskTemplate visaDocs = task(student, apply, "비자 신청", BaseDateType.DEPARTURE, -30, 1);
        doc(visaDocs, "여권", "외교부", ApplicantCondition.ALL, 1);
        doc(visaDocs, "비자 신청서", "공관", ApplicantCondition.ALL, 2);
        doc(visaDocs, "증명사진", null, ApplicantCondition.ALL, 3);
        doc(visaDocs, "재류자격인정증명서(COE)", "학교 경유", ApplicantCondition.ALL, 4);
        doc(visaDocs, "국외여행허가서", "병무청", ApplicantCondition.MILITARY_NOT_COMPLETED, 5);

        task(student, settle, "전입신고", BaseDateType.MOVE_IN, 14, 1);
        task(student, settle, "국민건강보험 가입", BaseDateType.MOVE_IN, 14, 2);
        task(student, settle, "자격외활동허가 신청 (아르바이트 시)", null, null, 3);
        task(student, stay, "재류기간 갱신 신청", BaseDateType.RESIDENCE_EXPIRY, -90, 1);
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
        tip(wh.get("관할 공관에 비자 신청"), "방문 전에 공지를 확인하세요",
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
        tip(student.get("재류기간 갱신 신청"), "서류는 여유 있게 미리",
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

    private TaskTemplate task(VisaType visaType, Stage stage, String title,
                              BaseDateType baseDateType, Integer offsetDays, int order) {
        return taskTemplateRepository.save(
                TaskTemplate.create(visaType, stage, title, SAMPLE_NOTE, baseDateType, offsetDays, order));
    }

    private void doc(TaskTemplate task, String name, String issuer, ApplicantCondition condition, int order) {
        doc(task, name, issuer, null, condition, order);
    }

    private void doc(TaskTemplate task, String name, String issuer, Integer validityDays,
                     ApplicantCondition condition, int order) {
        documentTemplateRepository.save(
                DocumentTemplate.create(task, name, null, issuer, validityDays, condition, true, order));
    }
}
