package com.visamate.home.service;

import com.visamate.community.service.PostService;
import com.visamate.document.entity.DocumentStatus;
import com.visamate.document.entity.UserDocument;
import com.visamate.home.dto.HomeSummaryResponse;
import com.visamate.home.dto.PopularPostResponse;
import com.visamate.phrase.dto.PhraseResponse;
import com.visamate.phrase.service.PhraseService;
import com.visamate.task.entity.UserTask;
import com.visamate.task.service.UserTaskService;
import com.visamate.visa.entity.UserVisa;
import com.visamate.visa.service.UserVisaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * 홈 화면 조합. 다른 모듈은 서비스로만 접근한다. 날짜 계산은 여기서(Clock 기준) 한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HomeService {

    static final int UPCOMING_DAYS = 7;
    static final int UPCOMING_LIMIT = 3;
    static final int POPULAR_DAYS = 14;
    static final int POPULAR_LIMIT = 3;

    private final UserVisaService userVisaService;
    private final UserTaskService userTaskService;
    private final PhraseService phraseService;
    private final PostService postService;
    private final Clock clock;

    /**
     * 가장 최근 등록 비자 기준 요약. 쿼리 2번: 비자(+종류·국가) 1번 + 타임라인 fetch join(할 일·템플릿·서류) 1번.
     */
    public HomeSummaryResponse getSummary(Long userId) {
        UserVisa visa = userVisaService.findLatestEntity(userId).orElse(null);
        if (visa == null) {
            return HomeSummaryResponse.empty();
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate departure = visa.getBaseDates().getDepartureDate();
        HomeSummaryResponse.Visa visaSummary = new HomeSummaryResponse.Visa(
                visa.getId(),
                visa.getVisaType().getName(),
                visa.getVisaType().getCountry().getName(),
                visa.getStatus().getLabel(),
                departure,
                departure == null ? null : ChronoUnit.DAYS.between(today, departure));

        List<UserTask> tasks = userTaskService.findTimelineTasks(visa.getId());
        int closed = (int) tasks.stream().filter(UserTask::isClosed).count();
        List<UserDocument> documents = tasks.stream().flatMap(task -> task.getDocuments().stream()).toList();
        int prepared = (int) documents.stream()
                .filter(d -> d.getStatus() == DocumentStatus.READY || d.getStatus() == DocumentStatus.SUBMITTED)
                .count();

        LocalDate horizon = today.plusDays(UPCOMING_DAYS);
        List<HomeSummaryResponse.UpcomingTask> upcoming = tasks.stream()
                .filter(task -> !task.isClosed() && task.getDueDate() != null && !task.getDueDate().isAfter(horizon))
                .sorted(Comparator.comparing(UserTask::getDueDate).thenComparing(UserTask::getId))
                .limit(UPCOMING_LIMIT)
                .map(task -> new HomeSummaryResponse.UpcomingTask(
                        task.getId(),
                        task.getTaskTemplate().getTitle(),
                        task.getDueDate(),
                        ChronoUnit.DAYS.between(today, task.getDueDate()),
                        task.isOverdue(today)))
                .toList();

        return new HomeSummaryResponse(visaSummary,
                new HomeSummaryResponse.Progress(closed, tasks.size()),
                new HomeSummaryResponse.Documents(prepared, documents.size()),
                upcoming);
    }

    /** 오늘(Asia/Seoul)의 표현. 날짜마다 결정적으로 바뀐다. 표현이 없으면 null */
    public PhraseResponse getPhraseOfTheDay(Long userId) {
        return phraseService.getPhraseOfTheDay(userId, LocalDate.now(clock));
    }

    /** 최근 14일 ACTIVE 글 중 (좋아요×2 + 댓글) 상위 3개, 모자라면 최신 글로 채움 */
    public List<PopularPostResponse> getPopularPosts() {
        return postService.getPopularPosts(POPULAR_DAYS, POPULAR_LIMIT).stream()
                .map(PopularPostResponse::from)
                .toList();
    }
}
