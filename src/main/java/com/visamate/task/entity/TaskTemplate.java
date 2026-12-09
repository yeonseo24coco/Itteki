package com.visamate.task.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.visa.entity.BaseDateType;
import com.visamate.visa.entity.Stage;
import com.visamate.visa.entity.VisaType;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 비자 종류별 공통 할 일 규칙. 사용자가 비자를 등록하면 이 목록으로 UserTask를 만든다.
 * 마감일 = baseDateType의 날짜 + offsetDays (음수면 기준일 이전). 기준이 없으면 기한 없는 할 일.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TaskTemplate extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visa_type_id")
    private VisaType visaType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id")
    private Stage stage;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private BaseDateType baseDateType;

    private Integer offsetDays;

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active;

    /** 기한 규칙(기준일+일수)이 공식 근거가 있는 기한이면 true, VisaMate가 권장하는 일정이면 false */
    @Column(nullable = false)
    private boolean dueRuleOfficial;

    /** 이 할 일의 근거가 되는 공식 페이지 (http/https) */
    @Column(length = 500)
    private String sourceUrl;

    public static TaskTemplate create(VisaType visaType, Stage stage, String title, String description,
                                      BaseDateType baseDateType, Integer offsetDays, int sortOrder) {
        return create(visaType, stage, title, description, baseDateType, offsetDays, sortOrder, false, null);
    }

    public static TaskTemplate create(VisaType visaType, Stage stage, String title, String description,
                                      BaseDateType baseDateType, Integer offsetDays, int sortOrder,
                                      boolean dueRuleOfficial, String sourceUrl) {
        TaskTemplate template = new TaskTemplate();
        template.visaType = visaType;
        template.stage = stage;
        template.title = title;
        template.description = description;
        template.baseDateType = baseDateType;
        template.offsetDays = offsetDays;
        template.sortOrder = sortOrder;
        template.active = true;
        template.dueRuleOfficial = dueRuleOfficial;
        template.sourceUrl = sourceUrl;
        return template;
    }

    public boolean hasDueDateRule() {
        return baseDateType != null && offsetDays != null;
    }

    public void changeDueDateRule(BaseDateType baseDateType, Integer offsetDays) {
        this.baseDateType = baseDateType;
        this.offsetDays = offsetDays;
    }

    /** 관리자 수정. 소속 비자 종류는 바꾸지 않는다 (단계는 같은 비자 종류의 것만) */
    public void update(Stage stage, String title, String description, BaseDateType baseDateType,
                       Integer offsetDays, int sortOrder, boolean dueRuleOfficial, String sourceUrl) {
        this.stage = stage;
        this.title = title;
        this.description = description;
        this.baseDateType = baseDateType;
        this.offsetDays = offsetDays;
        this.sortOrder = sortOrder;
        this.dueRuleOfficial = dueRuleOfficial;
        this.sourceUrl = sourceUrl;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
