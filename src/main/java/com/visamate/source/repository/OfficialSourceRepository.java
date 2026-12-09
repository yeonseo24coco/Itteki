package com.visamate.source.repository;

import com.visamate.source.entity.OfficialSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface OfficialSourceRepository extends JpaRepository<OfficialSource, Long> {

    /** 활성 문서 중 공통(visa_type null) + 지정한 비자 종류 것. id 순 */
    @Query("select s from OfficialSource s where s.active = true "
            + "and (s.visaType is null or s.visaType.id in :visaTypeIds) order by s.id")
    List<OfficialSource> findActiveForVisaTypes(@Param("visaTypeIds") Collection<Long> visaTypeIds);

    @Query("select s from OfficialSource s where s.active = true and s.visaType is null order by s.id")
    List<OfficialSource> findActiveCommon();

    /** 관리자 목록: 비자 종류 fetch join, 최신 등록순. active·q(제목, 소문자 like 패턴)는 null이면 조건 없음 */
    @Query("""
            select s from OfficialSource s left join fetch s.visaType
            where (:active is null or s.active = :active)
              and (:q is null or lower(s.title) like :q escape '\\')
            order by s.id desc
            """)
    List<OfficialSource> searchForAdmin(@Param("active") Boolean active, @Param("q") String q);

    @Query("select s from OfficialSource s left join fetch s.visaType where s.id = :id")
    java.util.Optional<OfficialSource> findWithVisaTypeById(@Param("id") Long id);
}
