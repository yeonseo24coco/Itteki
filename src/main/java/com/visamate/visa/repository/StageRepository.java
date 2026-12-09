package com.visamate.visa.repository;

import com.visamate.visa.entity.Stage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StageRepository extends JpaRepository<Stage, Long> {

    List<Stage> findByVisaTypeIdOrderBySortOrder(Long visaTypeId);
}
