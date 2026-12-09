package com.visamate.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 마감 알림(@Scheduled)과 ModerationAgent(@Async)용 설정.
 */
@Configuration
@EnableScheduling
@EnableAsync
public class SchedulerConfig {
}
