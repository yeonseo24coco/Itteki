package com.itteki.visa.repository;

import com.itteki.visa.entity.Stage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StageRepository extends JpaRepository<Stage, Long> {

    List<Stage> findByVisaTypeIdOrderBySortOrder(Long visaTypeId);
}
