package com.visamate.visa.repository;

import com.visamate.visa.entity.VisaType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VisaTypeRepository extends JpaRepository<VisaType, Long> {

    Optional<VisaType> findByCode(String code);

    @EntityGraph(attributePaths = "country")
    List<VisaType> findByActiveTrueOrderBySortOrder();

    Optional<VisaType> findByIdAndActiveTrue(Long id);

    boolean existsByCode(String code);

    /** 관리자 목록: 비활성 포함, 국가 함께 로딩 */
    @EntityGraph(attributePaths = "country")
    List<VisaType> findAllByOrderBySortOrderAscIdAsc();

    @org.springframework.data.jpa.repository.Query("select v from VisaType v join fetch v.country where v.id = :id")
    Optional<VisaType> findWithCountryById(@org.springframework.data.repository.query.Param("id") Long id);
}
