package com.visamate.admin.service;

import com.visamate.admin.dto.AdminDashboardResponse;
import com.visamate.ai.service.AiStatsService;
import com.visamate.community.service.ReportAdminService;
import com.visamate.global.config.ClockConfig;
import com.visamate.user.service.UserService;
import com.visamate.visa.service.UserVisaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 관리자 대시보드. 각 모듈 서비스의 집계 메서드(COUNT·GROUP BY 쿼리)만 모은다 — 엔티티를 읽지 않는다.
 * "오늘"은 Asia/Seoul 날짜.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminDashboardService {

    private final UserService userService;
    private final UserVisaService userVisaService;
    private final ReportAdminService reportAdminService;
    private final AiStatsService aiStatsService;
    private final Clock clock;

    public AdminDashboardResponse getDashboard() {
        Clock seoul = clock.withZone(ClockConfig.SEOUL);
        LocalDate today = LocalDate.now(seoul);
        return new AdminDashboardResponse(
                AdminDashboardResponse.Users.from(userService.getStats(today)),
                AdminDashboardResponse.Visas.from(userVisaService.getStats()),
                AdminDashboardResponse.Reports.from(reportAdminService.getStats()),
                AdminDashboardResponse.Ai.from(aiStatsService.getDailyStats(today)),
                LocalDateTime.now(seoul));
    }
}
