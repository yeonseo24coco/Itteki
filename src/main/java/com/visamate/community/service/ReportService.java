package com.visamate.community.service;

import com.visamate.community.CommunityPolicy;
import com.visamate.community.dto.CodeLabelResponse;
import com.visamate.community.dto.ModerationTarget;
import com.visamate.community.dto.ReportCreateRequest;
import com.visamate.community.dto.ReportCreatedResponse;
import com.visamate.community.entity.Comment;
import com.visamate.community.entity.Post;
import com.visamate.community.entity.Report;
import com.visamate.community.entity.ReportReason;
import com.visamate.community.entity.ReportStatus;
import com.visamate.community.entity.ReportTargetType;
import com.visamate.community.repository.CommentRepository;
import com.visamate.community.repository.PostRepository;
import com.visamate.community.repository.ReportRepository;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 사용자 신고. 서로 다른 사용자의 대기 신고가 CommunityPolicy.AUTO_HIDE_REPORT_THRESHOLD건이 되면 대상을 숨긴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    public List<CodeLabelResponse> getReasons() {
        return Arrays.stream(ReportReason.values())
                .map(reason -> new CodeLabelResponse(reason.name(), reason.getLabel()))
                .toList();
    }

    /**
     * 대상은 지금 모두에게 보이는 글·댓글만 (없거나 삭제·숨김이면 404).
     * 자기 글 400, 같은 대상 중복 409 (사전 확인 + (reporter, target) 유니크 제약).
     */
    @Transactional
    public ReportCreatedResponse create(Viewer viewer, ReportCreateRequest request) {
        ReportTarget target = findTarget(request.targetType(), request.targetId());
        if (target.authorId().equals(viewer.id())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "자신이 쓴 글은 신고할 수 없습니다.");
        }
        if (reportRepository.existsByReporterIdAndTargetTypeAndTargetId(
                viewer.id(), request.targetType(), request.targetId())) {
            throw new BusinessException(ErrorCode.ALREADY_REPORTED);
        }

        Report report = Report.create(userService.getUserEntity(viewer.id()), request.targetType(),
                request.targetId(), request.reason(), request.detail());
        try {
            reportRepository.saveAndFlush(report);
        } catch (DataIntegrityViolationException e) {
            // 사전 확인과 저장 사이에 같은 사람이 동시에 신고한 경우
            throw new BusinessException(ErrorCode.ALREADY_REPORTED);
        }

        long reporters = reportRepository.countDistinctReporters(
                request.targetType(), request.targetId(), ReportStatus.PENDING);
        if (reporters >= CommunityPolicy.AUTO_HIDE_REPORT_THRESHOLD) {
            target.hide().run();
        }
        eventPublisher.publishEvent(new ReportCreatedEvent(report.getId()));
        return new ReportCreatedResponse(report.getId());
    }

    /**
     * ModerationAgent용 조회: 신고 대상 본문(상태와 무관), 이 대상의 신고 사유 전부, 이미 있는 AI 요약.
     * 신고나 대상이 없으면 empty.
     */
    public Optional<ModerationTarget> getModerationTarget(Long reportId) {
        Report report = reportRepository.findById(reportId).orElse(null);
        if (report == null) {
            return Optional.empty();
        }
        List<Report> reports = reportRepository.findByTargetTypeAndTargetIdOrderByIdAsc(
                report.getTargetType(), report.getTargetId());
        List<String> reasons = reports.stream()
                .map(r -> r.getDetail() == null || r.getDetail().isBlank()
                        ? r.getReason().getLabel()
                        : r.getReason().getLabel() + ": " + r.getDetail())
                .toList();
        String existingSummary = reports.stream()
                .filter(r -> !r.getId().equals(reportId))
                .map(Report::getAiSummary)
                .filter(Objects::nonNull)
                .reduce((first, second) -> second)   // 가장 최근 것
                .orElse(null);
        return switch (report.getTargetType()) {
            case POST -> postRepository.findById(report.getTargetId())
                    .map(post -> new ModerationTarget(reportId, report.getTargetType(), report.getTargetId(),
                            post.getTitle(), post.getContent(), reasons, existingSummary));
            case COMMENT -> commentRepository.findById(report.getTargetId())
                    .map(comment -> new ModerationTarget(reportId, report.getTargetType(), report.getTargetId(),
                            null, comment.getContent(), reasons, existingSummary));
        };
    }

    /** ModerationAgent가 판별 요약을 저장한다. 신고·대상 상태는 바꾸지 않는다 */
    @Transactional
    public void attachAiSummary(Long reportId, String aiSummary) {
        reportRepository.findById(reportId).ifPresent(report -> report.attachAiSummary(aiSummary));
    }

    private ReportTarget findTarget(ReportTargetType type, Long targetId) {
        return switch (type) {
            case POST -> {
                Post post = postRepository.findById(targetId)
                        .filter(Post::isActive)
                        .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
                yield new ReportTarget(post.getAuthor().getId(), post::hide);
            }
            case COMMENT -> {
                Comment comment = commentRepository.findWithPostById(targetId)
                        .filter(found -> found.isVisible() && found.getPost().isActive())
                        .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND));
                yield new ReportTarget(comment.getAuthor().getId(), comment::hide);
            }
        };
    }

    private record ReportTarget(Long authorId, Runnable hide) {
    }
}
