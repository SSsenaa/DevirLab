package com.devirlab.repository;

import com.devirlab.domain.AcademicUnit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AcademicUnitRepository extends JpaRepository<AcademicUnit, String> {

    Optional<AcademicUnit> findByUnitName(String unitName);
}
