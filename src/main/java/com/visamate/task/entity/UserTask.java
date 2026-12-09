package com.visamate.task.entity;

import com.visamate.document.entity.DocumentTemplate;
import com.visamate.document.entity.UserDocument;
import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.visa.entity.UserVisa;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 사용자별 할 일. UserDocument의 애그리거트 루트다.
 * - 서류는 할 일과 생명주기가 같으므로 cascade ALL + orphanRemoval로 함께 저장·삭제한다.
 * - 상태 변경은 setter 대신 complete()/reschedule() 같은 메서드로만 하고, 변경 감지로 반영된다.
 */
@Entity
@Table(indexes = {
        @Index(name = "idx_user_task_user_visa", columnList = "user_visa_id"),
        @Index(name = "idx_user_task_status_due", columnList = "status, due_date")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTask extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_visa_id")
    private UserVisa userVisa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_template_id")
    private TaskTemplate taskTemplate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TaskStatus status;

    /** null = 기준일 미정 */
    @Column(name = "due_date")
    private LocalDate dueDate;

    private LocalDateTime completedAt;

    @Column(length = 1000)
    private String memo;

    @OneToMany(mappedBy = "userTask", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<UserDocument> documents = new ArrayList<>();

    public static UserTask create(UserVisa userVisa, TaskTemplate taskTemplate, LocalDate dueDate) {
        UserTask task = new UserTask();
        task.userVisa = userVisa;
        task.taskTemplate = taskTemplate;
        task.status = TaskStatus.TODO;
        task.dueDate = dueDate;
        return task;
    }

    /** 연관관계 편의 메서드: 양쪽을 함께 세팅한다. */
    public UserDocument addDocument(DocumentTemplate documentTemplate) {
        UserDocument document = UserDocument.create(this, documentTemplate);
        documents.add(document);
        return document;
    }

    /** orphanRemoval로 컬렉션에서 빠진 서류는 flush 시 삭제된다. */
    public void removeDocument(UserDocument document) {
        documents.remove(document);
    }

    public List<UserDocument> getDocuments() {
        return Collections.unmodifiableList(documents);
    }

    public void start() {
        if (status == TaskStatus.TODO) {
            this.status = TaskStatus.IN_PROGRESS;
        }
    }

    public void complete(LocalDateTime now) {
        this.status = TaskStatus.DONE;
        this.completedAt = now;
    }

    public void skip() {
        this.status = TaskStatus.SKIPPED;
        this.completedAt = null;
    }

    public void reopen() {
        this.status = TaskStatus.TODO;
        this.completedAt = null;
    }

    /**
     * 기준일이 바뀌었을 때 호출. 끝난 할 일은 기한을 바꾸지 않는다.
     *
     * @return 마감일이 실제로 바뀌었으면 true
     */
    public boolean reschedule(LocalDate newDueDate) {
        if (isClosed() || Objects.equals(dueDate, newDueDate)) {
            return false;
        }
        this.dueDate = newDueDate;
        return true;
    }

    public void changeMemo(String memo) {
        this.memo = memo;
    }

    public boolean isClosed() {
        return status == TaskStatus.DONE || status == TaskStatus.SKIPPED;
    }

    public boolean isOverdue(LocalDate today) {
        return !isClosed() && dueDate != null && dueDate.isBefore(today);
    }
}
