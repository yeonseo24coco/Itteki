package com.visamate.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * "오늘"을 주입받아 쓰기 위한 Clock. 서비스에서 LocalDate.now()를 직접 부르지 않으면
 * 테스트에서 고정된 날짜로 D-day·기한 지남 판정을 검증할 수 있다.
 */
@Configuration
public class ClockConfig {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock clock() {
        return Clock.system(SEOUL);
    }
}
