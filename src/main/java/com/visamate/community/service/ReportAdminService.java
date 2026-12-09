package com.visamate.community.service;

import com.visamate.community.CommunityPolicy;
import com.visamate.community.dto.ReportResolveRequest;
import com.visamate.community.dto.ReportStatsResponse;
import com.visamate.community.dto.ReportedTargetListResponse;
import com.visamate.community.dto.ReportedTargetResponse;
import com.visamate.community.entity.Comment;
import com.visamate.community.entity.Post;
import com.visamate.community.entity.PostStatus;
import com.visamate.community.entity.Report;
import com.visamate.community.entity.ReportReason;
import com.visamate.community.entity.ReportStatus;
import com.visamate.community.entity.ReportTargetType;
import com.visamate.community.repository.CommentRepository;
import com.visamate.community.repository.PostRepository;
import com.visamate.community.repository.ReportRepository;
import com.visamate.community.repository.ReportTargetGroup;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 관리자 신고 처리 (/api/admin/**, 권한은 SecurityConfig에서 확인).
 * 목록은 대상별로 묶고, 한 페이지에 쿼리 수가 일정하다 (묶음 1 + 신고 ≤2 + 글 ≤1 + 댓글 ≤1).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportAdminService {

    private final ReportRepository reportRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final Clock clock;

    public ReportedTargetListResponse getReportedTargets(ReportStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), CommunityPolicy.MAX_PAGE_SIZE));
        Slice<ReportTargetGroup> slice = reportRepository.findTargetGroups(status, pageable);
        List<ReportTargetGroup> groups = slice.getContent();

        List<Long> postIds = idsOf(groups, ReportTargetType.POST);
        List<Long> commentIds = idsOf(groups, ReportTargetType.COMMENT);
        Map<Long, Post> posts = postIds.isEmpty() ? Map.of()
                : postRepository.findWithAuthorByIdIn(postIds).stream()
                .collect(Collectors.toMap(Post::getId, Function.identity()));
        Map<Long, Comment> comments = commentIds.isEmpty() ? Map.of()
                : commentRepository.findWithAuthorAndPostByIdIn(commentIds).stream()
                .collect(Collectors.toMap(Comment::getId, Function.identity()));
        Map<String, List<Report>> reports = new LinkedHashMap<>();
        reports.putAll(reportsByTarget(status, ReportTargetType.POST, postIds));
        reports.putAll(reportsByTarget(status, ReportTargetType.COMMENT, commentIds));

        List<ReportedTargetResponse> items = new ArrayList<>();
        for (ReportTargetGroup group : groups) {
            List<Report> targetReports = reports.getOrDefault(key(group.targetType(), group.targetId()), List.of());
            if (group.targetType() == ReportTargetType.POST) {
                Post post = posts.get(group.targetId());
                if (post != null) {
                    items.add(toResponse(group, targetReports, post.getId(), post.getTitle(), post.getContent(),
                            post.getAuthor().getNickname(), post.getStatus().name()));
                }
            } else {
                Comment comment = comments.get(group.targetId());
                if (comment != null) {
                    items.add(toResponse(group, targetReports, comment.getPost().getId(),
                            CommunityPolicy.abbreviate(comment.getContent(), CommunityPolicy.COMMENT_TITLE_LENGTH),
                            comment.getContent(), comment.getAuthor().getNickname(), statusOf(comment)));
                }
            }
        }
        return new ReportedTargetListResponse(items, slice.hasNext());
    }

    /** 관리자 대시보드: COUNT 쿼리 4번. 정의는 ReportStatsResponse 참고 */
    public ReportStatsResponse getStats() {
        long pendingTargets = reportRepository.countPendingTargets(ReportTargetType.POST)
                + reportRepository.countPendingTargets(ReportTargetType.COMMENT);
        long autoHiddenTargets = reportRepository.countHiddenPostsWithPendingReports()
                + reportRepository.countHiddenCommentsWithPendingReports();
        return new ReportStatsResponse(pendingTargets, autoHiddenTargets);
    }

    /**
     * HIDE: 대상 숨김 + 대기 신고 ACCEPTED / RESTORE: 대상 복구 + 대기 신고 REJECTED. processedAt 기록.
     * 작성자가 이미 삭제한 대상은 상태를 바꾸지 않고 신고만 처리한다.
     */
    @Transactional
    public void resolve(ReportResolveRequest request) {
        boolean hide = request.action() == ReportResolveRequest.Action.HIDE;
        switch (request.targetType()) {
            case POST -> {
                Post post = postRepository.findById(request.targetId())
                        .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
                if (hide && post.getStatus() == PostStatus.ACTIVE) {
                    post.hide();
                } else if (!hide && post.getStatus() == PostStatus.HIDDEN) {
                    post.restore();
                }
            }
            case COMMENT -> {
                Comment comment = commentRepository.findById(request.targetId())
                        .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
                if (!comment.isDeleted()) {
                    if (hide) {
                        comment.hide();
                    } else {
                        comment.restore();
                    }
                }
            }
        }
        // 대상 상태 변경을 먼저 flush한 뒤 신고를 벌크 update
        reportRepository.processPending(request.targetType(), request.targetId(), ReportStatus.PENDING,
                hide ? ReportStatus.ACCEPTED : ReportStatus.REJECTED, LocalDateTime.now(clock));
    }

    private ReportedTargetResponse toResponse(ReportTargetGroup group, List<Report> reports, Long postId,
                                              String title, String content, String authorNickname,
                                              String targetStatus) {
        Map<ReportReason, Long> reasons = new LinkedHashMap<>();
        for (ReportReason reason : ReportReason.values()) {
            long count = reports.stream().filter(report -> report.getReason() == reason).count();
            if (count > 0) {
                reasons.put(reason, count);
            }
        }
        List<String> details = reports.stream().map(Report::getDetail).filter(Objects::nonNull).toList();
        String aiSummary = reports.stream().map(Report::getAiSummary).filter(Objects::nonNull)
                .findFirst().orElse(null); // 최근 신고부터 정렬되어 있다
        return new ReportedTargetResponse(group.targetType(), group.targetId(), postId, title, content,
                authorNickname, group.reportCount(), reasons, details, group.latestReportedAt(), targetStatus,
                aiSummary);
    }

    private Map<String, List<Report>> reportsByTarget(ReportStatus status, ReportTargetType type,
                                                      Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return reportRepository.findByTargets(status, type, ids).stream()
                .collect(Collectors.groupingBy(report -> key(type, report.getTargetId()), LinkedHashMap::new,
                        Collectors.toList()));
    }

    private static List<Long> idsOf(List<ReportTargetGroup> groups, ReportTargetType type) {
        return groups.stream().filter(group -> group.targetType() == type).map(ReportTargetGroup::targetId).toList();
    }

    private static String key(ReportTargetType type, Long id) {
        return type + ":" + id;
    }

    private static String statusOf(Comment comment) {
        if (comment.isDeleted()) {
            return PostStatus.DELETED.name();
        }
        return comment.isHidden() ? PostStatus.HIDDEN.name() : PostStatus.ACTIVE.name();
    }
}
