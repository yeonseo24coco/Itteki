package com.visamate.community.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 게시글·댓글 신고. 대상이 두 종류라 FK 대신 (targetType, targetId)로 가리킨다.
 * 같은 사람이 같은 대상을 두 번 신고하지 못하도록 유니크 제약을 둔다.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_report_target",
        columnNames = {"reporter_id", "target_type", "target_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id")
    private User reporter;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private ReportTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportReason reason;

    @Column(length = 500)
    private String detail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status;

    /** ModerationAgent가 남긴 판별 요약 */
    @Column(length = 1000)
    private String aiSummary;

    private LocalDateTime processedAt;

    public static Report create(User reporter, ReportTargetType targetType, Long targetId,
                                ReportReason reason, String detail) {
        Report report = new Report();
        report.reporter = reporter;
        report.targetType = targetType;
        report.targetId = targetId;
        report.reason = reason;
        report.detail = detail;
        report.status = ReportStatus.PENDING;
        return report;
    }

    public void attachAiSummary(String aiSummary) {
        this.aiSummary = aiSummary;
    }

    public void accept(LocalDateTime now) {
        this.status = ReportStatus.ACCEPTED;
        this.processedAt = now;
    }

    public void reject(LocalDateTime now) {
        this.status = ReportStatus.REJECTED;
        this.processedAt = now;
    }
}
