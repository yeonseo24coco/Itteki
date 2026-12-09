package com.visamate.document.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.task.entity.UserTask;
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

import java.time.LocalDate;

/**
 * 사용자의 서류 준비 상태. UserTask 애그리거트에 속하므로 UserTask.addDocument()로만 만든다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserDocument extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_task_id")
    private UserTask userTask;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_template_id")
    private DocumentTemplate documentTemplate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentStatus status;

    /** 발급일. 유효기간 판정 기준 */
    private LocalDate issuedDate;

    @Column(length = 255)
    private String originalFileName;

    @Column(length = 500)
    private String storedFilePath;

    /** UserTask.addDocument()에서만 호출한다. */
    public static UserDocument create(UserTask userTask, DocumentTemplate documentTemplate) {
        UserDocument document = new UserDocument();
        document.userTask = userTask;
        document.documentTemplate = documentTemplate;
        document.status = DocumentStatus.NOT_READY;
        return document;
    }

    public void markReady(LocalDate issuedDate) {
        this.status = DocumentStatus.READY;
        this.issuedDate = issuedDate;
    }

    /** 제출 완료. 발급일을 함께 받으면 기록한다 (null이면 비운다). */
    public void markSubmitted(LocalDate issuedDate) {
        this.status = DocumentStatus.SUBMITTED;
        this.issuedDate = issuedDate;
    }

    public void reset() {
        this.status = DocumentStatus.NOT_READY;
        this.issuedDate = null;
    }

    public void attachFile(String originalFileName, String storedFilePath) {
        this.originalFileName = originalFileName;
        this.storedFilePath = storedFilePath;
    }

    public void removeFile() {
        this.originalFileName = null;
        this.storedFilePath = null;
    }

    public boolean hasFile() {
        return storedFilePath != null;
    }

    /** 사용자가 아직 아무것도 하지 않은 서류 (미준비 + 발급일 없음 + 파일 없음). 프로필 변경 시 이것만 지울 수 있다. */
    public boolean isUntouched() {
        return status == DocumentStatus.NOT_READY && issuedDate == null && !hasFile();
    }
}
