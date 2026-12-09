package com.visamate.visa.repository;

import com.visamate.visa.entity.ApplicationPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ApplicationPeriodRepository extends JpaRepository<ApplicationPeriod, Long> {

    /** 기준일 이후에 끝나는(진행 중이거나 다가오는) 접수 기간 */
    @Query("""
            select p from ApplicationPeriod p
            where p.visaType.id = :visaTypeId and p.endDate >= :date
            order by p.startDate
            """)
    List<ApplicationPeriod> findUpcoming(@Param("visaTypeId") Long visaTypeId, @Param("date") LocalDate date);

    List<ApplicationPeriod> findByVisaTypeIdOrderByApplicationYearDescRoundNoAsc(Long visaTypeId);

    boolean existsByVisaTypeIdAndApplicationYearAndRoundNo(Long visaTypeId, int applicationYear, int roundNo);

    boolean existsByVisaTypeIdAndApplicationYearAndRoundNoAndIdNot(Long visaTypeId, int applicationYear, int roundNo,
                                                                   Long id);
}
