package com.safetyintel.repository;

import com.safetyintel.entity.PermitVerdict;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PermitVerdictRepository extends JpaRepository<PermitVerdict, Long> {

    List<PermitVerdict> findByPermitIdOrderByEvaluatedAtDesc(String permitId);

    List<PermitVerdict> findAllByOrderByEvaluatedAtDesc();
}
