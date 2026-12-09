package com.visamate.document.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.task.entity.TaskTemplate;
import com.visamate.user.entity.UserProfile;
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
 * 할 일 템플릿에 딸린 필요 서류 규칙. 유효기간·양식 버전처럼 바뀌는 값은 여기서 관리한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DocumentTemplate extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_template_id")
    private TaskTemplate taskTemplate;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 2000)
    private String description;

    /** 발급처 (예: 정부24, 은행) */
    @Column(length = 100)
    private String issuer;

    /** 발급일로부터 유효 일수. null = 유효기간 없음. 판정은 DocumentValidityChecker가 한다 */
    private Integer validityDays;

    @Column(length = 30)
    private String formVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ApplicantCondition applicantCondition;

    @Column(nullable = false)
    private boolean required;

    @Column(nullable = false)
    private int sortOrder;

    /** 비활성 템플릿은 신규 생성·프로필 동기화·체크리스트에서 제외된다 (이미 만든 UserDocument는 그대로) */
    @Column(nullable = false)
    private boolean active = true;

    public static DocumentTemplate create(TaskTemplate taskTemplate, String name, String description, String issuer,
                                          Integer validityDays, ApplicantCondition applicantCondition,
                                          boolean required, int sortOrder) {
        DocumentTemplate template = new DocumentTemplate();
        template.taskTemplate = taskTemplate;
        template.name = name;
        template.description = description;
        template.issuer = issuer;
        template.validityDays = validityDays;
        template.applicantCondition = applicantCondition == null ? ApplicantCondition.ALL : applicantCondition;
        template.required = required;
        template.sortOrder = sortOrder;
        return template;
    }

    /** 관리자 수정 */
    public void update(String name, String description, String issuer, Integer validityDays, String formVersion,
                       ApplicantCondition applicantCondition, boolean required, int sortOrder) {
        this.name = name;
        this.description = description;
        this.issuer = issuer;
        this.validityDays = validityDays;
        this.formVersion = formVersion;
        this.applicantCondition = applicantCondition == null ? ApplicantCondition.ALL : applicantCondition;
        this.required = required;
        this.sortOrder = sortOrder;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public boolean appliesTo(UserProfile profile) {
        return applicantCondition.appliesTo(profile);
    }

    public void changeFormVersion(String formVersion) {
        this.formVersion = formVersion;
    }

    public void changeValidityDays(Integer validityDays) {
        this.validityDays = validityDays;
    }
}
