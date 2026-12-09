package com.visamate.visa.entity;

import com.visamate.global.entity.BaseTimeEntity;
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
 * 비자 종류 (예: 일본 워킹홀리데이). 모든 *Template의 기준이 된다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VisaType extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id")
    private Country country;

    /** 예: JP_WORKING_HOLIDAY */
    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 1000)
    private String description;

    /** 서비스에서 지원(템플릿 준비 완료)하는 비자만 true. 사용자 등록 화면에는 active만 노출 */
    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private int sortOrder;

    public static VisaType create(Country country, String code, String name, String description, int sortOrder) {
        VisaType visaType = new VisaType();
        visaType.country = country;
        visaType.code = code;
        visaType.name = name;
        visaType.description = description;
        visaType.sortOrder = sortOrder;
        visaType.active = true;
        return visaType;
    }

    public void update(String name, String description, int sortOrder) {
        this.name = name;
        this.description = description;
        this.sortOrder = sortOrder;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }
}
