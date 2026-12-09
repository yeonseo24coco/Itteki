package com.visamate.visa.repository;

import com.visamate.visa.dto.VisaStatsResponse;
import com.visamate.visa.entity.UserVisa;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserVisaRepository extends JpaRepository<UserVisa, Long> {

    /** 내 비자 목록: 비자 종류·국가·공관을 함께 로딩 (@EntityGraph = 선언형 fetch join) */
    @EntityGraph(attributePaths = {"visaType", "visaType.country", "office"})
    List<UserVisa> findByUserIdOrderByCreatedAtDesc(Long userId);

    /** 소유자 검증을 겸한 단건 조회. 남의 비자면 empty → 404 */
    @EntityGraph(attributePaths = {"visaType", "visaType.country", "office"})
    Optional<UserVisa> findByIdAndUserId(Long id, Long userId);

    /** 홈 화면: 가장 최근에 등록한 내 비자 1건 (비자 종류·국가 함께 로딩) */
    @EntityGraph(attributePaths = {"visaType", "visaType.country"})
    Optional<UserVisa> findFirstByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    /** 관리자 대시보드: 비자 종류별 등록 수 (많은 순, 같으면 이름 순) */
    @Query("""
            select new com.visamate.visa.dto.VisaStatsResponse$TypeCount(t.name, count(v))
            from UserVisa v join v.visaType t
            group by t.id, t.name
            order by count(v) desc, t.name asc
            """)
    List<VisaStatsResponse.TypeCount> countByVisaType();

    long countByVisaTypeId(Long visaTypeId);

    /** 관리자: 비자 종류별 등록 수 (등록이 없는 종류는 빠진다) */
    @Query("select new com.visamate.visa.repository.VisaTypeUserCount(v.visaType.id, count(v)) "
            + "from UserVisa v group by v.visaType.id")
    List<VisaTypeUserCount> countAllByVisaType();
}
