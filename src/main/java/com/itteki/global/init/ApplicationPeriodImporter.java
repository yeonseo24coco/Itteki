package com.itteki.global.init;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itteki.visa.entity.ApplicationPeriod;
import com.itteki.visa.entity.VisaType;
import com.itteki.visa.repository.ApplicationPeriodRepository;
import com.itteki.visa.repository.VisaTypeRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 예약 작업이 써 둔 워킹홀리데이 접수 일정 JSON을 기동 시 DB로 가져온다.
 * SampleDataLoader(ApplicationRunner)가 끝난 뒤(ApplicationReadyEvent)에 실행된다.
 *
 * - 없는 (year, round)만 추가한다. 기존 행은 수정·삭제하지 않는다 (관리자가 고친 값 보존).
 * - 파일은 웹 페이지를 AI가 읽어 만든 값이라 신뢰하지 않고 검증한다. 파일 내용은 로그에 그대로 남기지 않는다.
 * - 파일이 없거나 깨져 있어도 서버 기동은 실패하지 않는다.
 */
@Slf4j
@Component
@Profile("local")
public class ApplicationPeriodImporter {

    static final String VISA_CODE = "JP_WORKING_HOLIDAY";
    static final String SOURCE_HOST = "www.kr.emb-japan.go.jp";
    static final int MAX_FILE_BYTES = 64 * 1024;
    static final int MAX_PERIODS = 8;
    static final int MAX_PERIOD_DAYS = 31;

    private final VisaTypeRepository visaTypeRepository;
    private final ApplicationPeriodRepository periodRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String path;

    public ApplicationPeriodImporter(VisaTypeRepository visaTypeRepository,
                                     ApplicationPeriodRepository periodRepository,
                                     ObjectMapper objectMapper,
                                     Clock clock,
                                     @Value("${itteki.application-period-import.path:data/wh-schedule.local.json}") String path) {
        this.visaTypeRepository = visaTypeRepository;
        this.periodRepository = periodRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.path = path;
    }

    /** 설정 경로가 비어 있으면 가져오지 않는다 (테스트) */
    @EventListener(ApplicationReadyEvent.class)
    public void importOnStartup() {
        if (path == null || path.isBlank()) {
            return;
        }
        try {
            importFrom(Path.of(path));
        } catch (Exception e) {
            log.warn("접수 일정 가져오기를 건너뜁니다: {}", e.getClass().getSimpleName());
        }
    }

    /** @return 새로 추가한 접수 기간 수. 어떤 경우에도 예외를 던지지 않는다 */
    int importFrom(Path file) {
        int added = 0;
        try {
            if (!Files.isRegularFile(file)) {
                return 0;
            }
            byte[] bytes;
            try (InputStream in = Files.newInputStream(file)) {
                bytes = in.readNBytes(MAX_FILE_BYTES + 1);
            }
            if (bytes.length > MAX_FILE_BYTES) {
                log.warn("접수 일정 파일이 너무 커서 건너뜁니다 (상한 {}바이트)", MAX_FILE_BYTES);
                return 0;
            }
            JsonNode root = objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(bytes);
            if (!isOfficialSource(root.path("sourceUrl"))) {
                log.warn("접수 일정 파일의 sourceUrl이 https://{} 주소가 아니어서 건너뜁니다", SOURCE_HOST);
                return 0;
            }
            LocalDate checkedOn = OffsetDateTime.parse(root.path("checkedAt").asText()).toLocalDate();
            JsonNode periods = root.path("periods");
            if (!periods.isArray() || periods.size() > MAX_PERIODS) {
                log.warn("접수 일정 파일의 periods는 {}개 이하의 배열이어야 해서 건너뜁니다", MAX_PERIODS);
                return 0;
            }
            VisaType visaType = visaTypeRepository.findByCode(VISA_CODE).orElse(null);
            if (visaType == null) {
                log.warn("비자 종류 {}가 없어 접수 일정을 가져오지 않습니다", VISA_CODE);
                return 0;
            }
            String note = "예약 확인으로 가져옴(확인일 " + checkedOn + ") · 공식 페이지와 대조 필요";
            for (int i = 0; i < periods.size(); i++) {
                try {
                    if (add(visaType, periods.get(i), note)) {
                        added++;
                    }
                } catch (Exception e) {
                    // 사유는 우리가 만든 문장만 남긴다 (파일의 값이 로그에 섞이지 않게)
                    String reason = e instanceof InvalidItem ? e.getMessage() : e.getClass().getSimpleName();
                    log.warn("접수 일정 {}번째 항목을 건너뜁니다: {}", i + 1, reason);
                }
            }
        } catch (IOException | RuntimeException e) {
            log.warn("접수 일정 파일을 읽지 못해 건너뜁니다: {}", e.getClass().getSimpleName());
        }
        if (added > 0) {
            log.info("접수 일정 {}건을 추가했습니다", added);
        }
        return added;
    }

    private boolean add(VisaType visaType, JsonNode item, String note) {
        int year = integer(item, "year");
        int round = integer(item, "round");
        LocalDate start = LocalDate.parse(item.path("startDate").asText());
        LocalDate end = LocalDate.parse(item.path("endDate").asText());

        int thisYear = LocalDate.now(clock).getYear();
        require(year >= thisYear && year <= thisYear + 2, "year는 올해부터 2년 뒤까지");
        require(round >= 1 && round <= 4, "round는 1~4");
        require(!start.isAfter(end), "startDate가 endDate보다 뒤");
        require(start.getYear() == year || start.getYear() == year - 1, "startDate의 연도가 year와 맞지 않음");
        require(ChronoUnit.DAYS.between(start, end) < MAX_PERIOD_DAYS, "접수 기간이 31일 초과");

        if (periodRepository.existsByVisaTypeIdAndApplicationYearAndRoundNo(visaType.getId(), year, round)) {
            return false;
        }
        periodRepository.save(ApplicationPeriod.create(visaType, year, round, start, end, note));
        return true;
    }

    private static boolean isOfficialSource(JsonNode node) {
        if (!node.isTextual()) {
            return false;
        }
        URI uri = URI.create(node.asText());
        return "https".equals(uri.getScheme()) && SOURCE_HOST.equals(uri.getHost());
    }

    private static int integer(JsonNode item, String field) {
        JsonNode node = item.path(field);
        require(node.isIntegralNumber() && node.canConvertToInt(), field + "는 정수");
        return node.intValue();
    }

    private static void require(boolean valid, String reason) {
        if (!valid) {
            throw new InvalidItem(reason);
        }
    }

    private static final class InvalidItem extends RuntimeException {
        private InvalidItem(String reason) {
            super(reason);
        }
    }
}
