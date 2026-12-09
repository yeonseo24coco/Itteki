package com.visamate.visa.entity;

import com.visamate.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Country extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ISO 3166-1 alpha-2 (예: JP) */
    @Column(nullable = false, unique = true, length = 2)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    public static Country create(String code, String name) {
        Country country = new Country();
        country.code = code;
        country.name = name;
        return country;
    }
}
