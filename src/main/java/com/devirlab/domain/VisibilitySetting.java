package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Domain model class: VisibilitySetting (visibilityLevel, updatedDate).
 * Association "has": each Project has exactly one VisibilitySetting (Project.visibilitySetting).
 */
@Entity
@Table(name = "visibility_settings")
public class VisibilitySetting {

    /** Technical key (the conceptual model has no identifier for this class). */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VisibilityLevel visibilityLevel;

    @Column(nullable = false)
    private LocalDateTime updatedDate;

    public VisibilitySetting() {
    }

    public VisibilitySetting(VisibilityLevel visibilityLevel) {
        this.visibilityLevel = visibilityLevel;
        this.updatedDate = LocalDateTime.now();
    }

    @PrePersist
    void onCreate() {
        if (updatedDate == null) {
            updatedDate = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public VisibilityLevel getVisibilityLevel() {
        return visibilityLevel;
    }

    /** Changing the level also refreshes updatedDate (US-19). */
    public void setVisibilityLevel(VisibilityLevel visibilityLevel) {
        this.visibilityLevel = visibilityLevel;
        this.updatedDate = LocalDateTime.now();
    }

    public LocalDateTime getUpdatedDate() {
        return updatedDate;
    }
}
