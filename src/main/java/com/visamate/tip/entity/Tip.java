package com.visamate.tip.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.task.entity.TaskTemplate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * 할 일별 꿀팁.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tip extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_template_id")
    private TaskTemplate taskTemplate;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active;

    public static Tip create(TaskTemplate taskTemplate, String title, String content, int sortOrder) {
        Tip tip = new Tip();
        tip.taskTemplate = taskTemplate;
        tip.title = title;
        tip.content = content;
        tip.sortOrder = sortOrder;
        tip.active = true;
        return tip;
    }

    public void edit(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public void deactivate() {
        this.active = false;
    }
}
