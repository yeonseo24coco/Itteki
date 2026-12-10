package com.itteki.global.init;

import com.itteki.visa.entity.ApplicationPeriod;
import com.itteki.visa.entity.VisaType;
import com.itteki.visa.repository.ApplicationPeriodRepository;
import com.itteki.visa.repository.VisaTypeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 접수 일정 JSON 가져오기. 설정 경로는 테스트에서 비워 두고(실제 파일을 읽지 않음) 임시 파일로 검증한다 */
@SpringBootTest
@Transactional
class ApplicationPeriodImporterTest {

    private static final String SOURCE = "https://www.kr.emb-japan.go.jp/itpr_ko/visa_working.html";

    @Autowired ApplicationPeriodImporter importer;
    @Autowired ApplicationPeriodRepository periodRepository;
    @Autowired VisaTypeRepository visaTypeRepository;
    @Autowired Clock clock;

    @TempDir Path dir;

    @Test
    @DisplayName("없는 (year, round)만 추가하고 note에 확인일을 남긴다. 다시 실행해도 중복되지 않는다")
    void importsOnceOnly() throws IOException {
        int year = nextYear();
        Path file = write(file(SOURCE, item(year, 1, year + "-01-18", year + "-01-22"),
                // 1차 접수가 전년도에 시작하는 경우도 허용
                item(year, 2, (year - 1) + "-12-28", year + "-01-05"),
                // 파일 안의 중복
                item(year, 1, year + "-02-01", year + "-02-05")));

        assertThat(importer.importFrom(file)).isEqualTo(2);
        assertThat(importer.importFrom(file)).isZero();

        assertThat(periodsOf(year)).hasSize(2);
        ApplicationPeriod first = periodsOf(year).get(0);
        assertThat(first.getStartDate()).isEqualTo(LocalDate.of(year, 1, 18));
        assertThat(first.getEndDate()).isEqualTo(LocalDate.of(year, 1, 22));
        assertThat(first.getNote()).isEqualTo("예약 확인으로 가져옴(확인일 2026-12-14) · 공식 페이지와 대조 필요");
    }

    @Test
    @DisplayName("이미 있는 행은 파일의 값이 달라도 수정하지 않는다")
    void keepsExistingRows() throws IOException {
        int year = nextYear();
        periodRepository.save(ApplicationPeriod.create(wh(), year, 1,
                LocalDate.of(year, 1, 4), LocalDate.of(year, 1, 8), "관리자가 고친 값"));
        long before = periodRepository.count();

        assertThat(importer.importFrom(write(file(SOURCE, item(year, 1, year + "-01-18", year + "-01-22"))))).isZero();

        assertThat(periodRepository.count()).isEqualTo(before);
        assertThat(periodsOf(year)).singleElement().satisfies(p -> {
            assertThat(p.getStartDate()).isEqualTo(LocalDate.of(year, 1, 4));
            assertThat(p.getNote()).isEqualTo("관리자가 고친 값");
        });
    }

    @Test
    @DisplayName("잘못된 항목만 건너뛴다: 연도·회차·날짜·순서·기간·타입")
    void skipsInvalidItems() throws IOException {
        int year = nextYear();
        Path file = write(file(SOURCE,
                item(year, 0, year + "-01-18", year + "-01-22"),
                item(year, 5, year + "-01-18", year + "-01-22"),
                item(year, 1, year + "-02-30", year + "-03-02"),
                item(year, 1, year + "-01-22", year + "-01-18"),
                item(year, 1, year + "-01-01", year + "-02-01"),
                item(year, 1, (year - 2) + "-01-01", (year - 2) + "-01-05"),
                "{\"year\":\"" + year + "\",\"round\":1,\"startDate\":\"" + year + "-01-18\",\"endDate\":\"" + year + "-01-22\"}",
                item(year, 4, year + "-10-01", year + "-10-31")));

        assertThat(importer.importFrom(file)).isEqualTo(1);
        assertThat(periodsOf(year)).singleElement()
                .satisfies(p -> assertThat(p.getRoundNo()).isEqualTo(4));

        int tooFar = year + 2;
        int past = year - 2;
        assertThat(importer.importFrom(write(file(SOURCE,
                item(tooFar, 1, tooFar + "-01-18", tooFar + "-01-22"),
                item(past, 1, past + "-01-18", past + "-01-22"))))).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://www.kr.emb-japan.go.jp/a",
            "https://kr.emb-japan.go.jp/a",
            "https://www.kr.emb-japan.go.jp.evil.example/a",
            "https://www.kr.emb-japan.go.jp@evil.example/a",
            "https://evil.example/https://www.kr.emb-japan.go.jp",
            "not a url", ""})
    @DisplayName("sourceUrl이 대사관 https 주소가 아니면 파일 전체를 거부")
    void rejectsOtherSources(String url) throws IOException {
        int year = nextYear();

        assertThat(importer.importFrom(write(file(url, item(year, 1, year + "-01-18", year + "-01-22"))))).isZero();
        assertThat(periodsOf(year)).isEmpty();
    }

    @Test
    @DisplayName("깨진 파일·없는 파일·너무 큰 파일·항목 초과여도 예외 없이 아무것도 추가하지 않는다")
    void toleratesBadFiles() throws IOException {
        int year = nextYear();
        String valid = file(SOURCE, item(year, 1, year + "-01-18", year + "-01-22"));
        String nine = item(year, 1, year + "-01-18", year + "-01-22");
        String[] bad = {
                "{\"checkedAt\":", "", "null", "[]", valid + " garbage",
                valid.replace("2026-12-14T10:04:00+09:00", "yesterday"),
                valid + " ".repeat(ApplicationPeriodImporter.MAX_FILE_BYTES),
                file(SOURCE, nine, nine, nine, nine, nine, nine, nine, nine, nine),
        };

        for (String content : bad) {
            assertThat(importer.importFrom(write(content))).isZero();
        }
        assertThat(importer.importFrom(dir.resolve("missing.json"))).isZero();
        assertThat(importer.importFrom(dir)).isZero();
        assertThat(periodsOf(year)).isEmpty();
    }

    private int nextYear() {
        return LocalDate.now(clock).getYear() + 1;
    }

    private VisaType wh() {
        return visaTypeRepository.findByCode(ApplicationPeriodImporter.VISA_CODE).orElseThrow();
    }

    private List<ApplicationPeriod> periodsOf(int year) {
        return periodRepository.findByVisaTypeIdOrderByApplicationYearDescRoundNoAsc(wh().getId()).stream()
                .filter(p -> p.getApplicationYear() == year)
                .toList();
    }

    private Path write(String content) throws IOException {
        return Files.writeString(dir.resolve("wh-schedule.json"), content);
    }

    private static String file(String sourceUrl, String... items) {
        return "{\"checkedAt\":\"2026-12-14T10:04:00+09:00\",\"sourceUrl\":\"" + sourceUrl
                + "\",\"periods\":[" + String.join(",", items) + "]}";
    }

    private static String item(int year, int round, String start, String end) {
        return "{\"year\":%d,\"round\":%d,\"startDate\":\"%s\",\"endDate\":\"%s\"}".formatted(year, round, start, end);
    }
}
