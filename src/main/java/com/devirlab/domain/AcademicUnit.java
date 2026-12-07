package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Domain model class: AcademicUnit (unitId, unitName). Association "belongs to" is Project.academicUnit. */
@Entity
@Table(name = "academic_units")
public class AcademicUnit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "unit_id", nullable = false, updatable = false)
    private String unitId;

    @Column(nullable = false, unique = true)
    private String unitName;

    public AcademicUnit() {
    }

    public AcademicUnit(String unitName) {
        this.unitName = unitName;
    }

    public String getUnitId() {
        return unitId;
    }

    public String getUnitName() {
        return unitName;
    }

    public void setUnitName(String unitName) {
        this.unitName = unitName;
    }
}
