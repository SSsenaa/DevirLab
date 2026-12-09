package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Domain model class: SupportProgram (programId, programName).
 * A competition or funding program a project took part in, e.g. TEKNOFEST or TÜBİTAK 2209-A.
 * It is separate from Category (the project type), because a Graduation Project can also be a 2209-A project.
 * Association "supported by" is Project.supportPrograms (0..*).
 */
@Entity
@Table(name = "support_programs")
public class SupportProgram {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "program_id", nullable = false, updatable = false)
    private String programId;

    @Column(nullable = false, unique = true)
    private String programName;

    public SupportProgram() {
    }

    public SupportProgram(String programName) {
        this.programName = programName;
    }

    public String getProgramId() {
        return programId;
    }

    public String getProgramName() {
        return programName;
    }

    public void setProgramName(String programName) {
        this.programName = programName;
    }
}
