package com.visamate.source.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.visa.entity.VisaType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * AI 답변의 근거가 되는 공식 문서 (대사관 안내문, 외교부 공지 등).
 * VisaQnaAgent는 여기 저장된 본문만 근거로 답하고 출처(url)를 함께 돌려준다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OfficialSource extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 특정 비자 전용 문서면 지정, 공통 문서면 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visa_type_id")
    private VisaType visaType;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 500)
    private String url;

    /** 발행 기관 */
    @Column(length = 100)
    private String publisher;

    @Lob
    @Column(nullable = false, length = 20000)
    private String content;

    /** 본문을 확인·수집한 날짜. 오래된 문서는 재확인 대상 */
    @Column(nullable = false)
    private LocalDate retrievedOn;

    @Column(nullable = false)
    private boolean active;

    public static OfficialSource create(VisaType visaType, String title, String url, String publisher,
                                        String content, LocalDate retrievedOn) {
        OfficialSource source = new OfficialSource();
        source.visaType = visaType;
        source.title = title;
        source.url = url;
        source.publisher = publisher;
        source.content = content;
        source.retrievedOn = retrievedOn;
        source.active = true;
        return source;
    }

    public void refresh(String content, LocalDate retrievedOn) {
        this.content = content;
        this.retrievedOn = retrievedOn;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    /** 관리자 수정. AI Q&A가 이 엔티티를 그대로 읽으므로 저장 즉시 반영된다 */
    public void update(VisaType visaType, String title, String url, String publisher,
                       String content, LocalDate retrievedOn) {
        this.visaType = visaType;
        this.title = title;
        this.url = url;
        this.publisher = publisher;
        this.content = content;
        this.retrievedOn = retrievedOn;
    }
}
