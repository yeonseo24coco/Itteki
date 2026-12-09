package com.visamate.visa.repository;

import com.visamate.user.entity.Region;
import com.visamate.visa.entity.Office;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OfficeRepository extends JpaRepository<Office, Long> {

    /** 값 타입 컬렉션(jurisdictions)을 join해서 거주지 관할 공관을 찾는다. OfficeResolver가 사용 */
    @Query("""
            select o from Office o
            join o.jurisdictions r
            where o.country.id = :countryId and r = :region
            """)
    Optional<Office> findByCountryAndRegion(@Param("countryId") Long countryId, @Param("region") Region region);

    /** 관리자 목록: 국가·관할 지역을 함께 로딩 (컬렉션 하나만 fetch) */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"country", "jurisdictions"})
    List<Office> findAllByOrderByIdAsc();

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"country", "jurisdictions"})
    Optional<Office> findWithJurisdictionsById(Long id);

    /** 같은 국가의 다른 공관이 이미 관할하는 지역 수 (OfficeResolver는 지역당 공관 1개를 전제한다) */
    @Query("""
            select count(r) from Office o join o.jurisdictions r
            where o.country.id = :countryId and r in :regions and o.id <> :excludeId
            """)
    long countConflictingJurisdictions(@Param("countryId") Long countryId, @Param("regions") java.util.Collection<Region> regions,
                                       @Param("excludeId") Long excludeId);
}
