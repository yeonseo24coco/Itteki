package com.visamate.home.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 홈 요약: 가장 최근 등록한 비자 기준. 비자가 없으면 visa·progress·documents = null, upcomingTasks = [].
 * 날짜 계산(D-day·남은 일수·기한 지남)은 모두 서버(Clock, Asia/Seoul)에서 한다.
 */
public record HomeSummaryResponse(
        Visa visa,
        Progress progress,
        Documents documents,
        List<UpcomingTask> upcomingTasks
) {

    public static HomeSummaryResponse empty() {
        return new HomeSummaryResponse(null, null, null, List.of());
    }

    /** daysUntilDeparture: 출국일까지 남은 일수(오늘=0, 지났으면 음수). 출국일 미정이면 departureDate·daysUntilDeparture 모두 null */
    public record Visa(Long id, String visaTypeName, String countryName, String statusLabel,
                       LocalDate departureDate, Long daysUntilDeparture) {
    }

    /** 완료·건너뛴 할 일 수 / 전체 할 일 수 */
    public record Progress(int closed, int total) {
    }

    /** 준비 완료 + 제출 완료 서류 수 / 전체 서류 수 */
    public record Documents(int prepared, int total) {
    }

    /** 미완료이면서 마감이 지났거나 7일 이내인 할 일. daysLeft 음수 = 지남 */
    public record UpcomingTask(Long id, String title, LocalDate dueDate, long daysLeft, boolean overdue) {
    }
}
