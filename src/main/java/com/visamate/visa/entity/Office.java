package com.visamate.visa.entity;

import com.visamate.global.entity.BaseTimeEntity;
import com.visamate.user.entity.Region;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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

import java.util.HashSet;
import java.util.Set;

/**
 * 비자를 접수하는 공관 (대사관·총영사관).
 * 관할 지역은 값 타입 컬렉션(office_jurisdiction 테이블)으로 둔다 — 독립 생명주기가 없는 값이라 엔티티로 만들지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Office extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 어느 나라의 공관인지 (일본) */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "country_id")
    private Country country;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 300)
    private String address;

    @Column(length = 30)
    private String phone;

    @Column(length = 500)
    private String websiteUrl;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "office_jurisdiction", joinColumns = @JoinColumn(name = "office_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "region", nullable = false, length = 30)
    private Set<Region> jurisdictions = new HashSet<>();

    public static Office create(Country country, String name, String address, String phone, String websiteUrl) {
        Office office = new Office();
        office.country = country;
        office.name = name;
        office.address = address;
        office.phone = phone;
        office.websiteUrl = websiteUrl;
        return office;
    }

    public void update(Country country, String name, String address, String phone, String websiteUrl) {
        this.country = country;
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.websiteUrl = websiteUrl;
    }

    public void changeJurisdictions(Set<Region> regions) {
        jurisdictions.clear();
        jurisdictions.addAll(regions);
    }

    public boolean covers(Region region) {
        return jurisdictions.contains(region);
    }
}
