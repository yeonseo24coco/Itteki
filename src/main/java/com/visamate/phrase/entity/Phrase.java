package com.visamate.phrase.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.task.entity.TaskTemplate;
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
 * 상황별 일본어 표현. 특정 할 일(예: 전입신고)과 연결하면 타임라인에서 바로 보여줄 수 있다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Phrase extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PhraseCategory category;

    /** 관련 할 일. 없으면 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_template_id")
    private TaskTemplate taskTemplate;

    /** 상황 설명 (예: 전입신고 창구에서) */
    @Column(nullable = false, length = 100)
    private String situation;

    @Column(nullable = false, length = 500)
    private String korean;

    @Column(nullable = false, length = 500)
    private String japanese;

    /** 읽는 법 (히라가나) */
    @Column(length = 500)
    private String reading;

    @Column(nullable = false)
    private int sortOrder;

    public static Phrase create(PhraseCategory category, TaskTemplate taskTemplate, String situation,
                                String korean, String japanese, String reading, int sortOrder) {
        Phrase phrase = new Phrase();
        phrase.category = category;
        phrase.taskTemplate = taskTemplate;
        phrase.situation = situation;
        phrase.korean = korean;
        phrase.japanese = japanese;
        phrase.reading = reading;
        phrase.sortOrder = sortOrder;
        return phrase;
    }

    public void edit(String situation, String korean, String japanese, String reading) {
        this.situation = situation;
        this.korean = korean;
        this.japanese = japanese;
        this.reading = reading;
    }
}
