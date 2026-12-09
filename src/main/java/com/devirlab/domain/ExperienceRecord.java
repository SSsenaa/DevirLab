package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Domain model class: ExperienceRecord.
 * Attributes: developmentProcess, attemptedMethods, challenges,
 * lessonsLearned, recommendations, continuationPoints.
 * Association "includes": each Project has exactly one ExperienceRecord and
 * the record cannot exist without its Project (composition).
 */
@Entity
@Table(name = "experience_records")
public class ExperienceRecord {

    /** Technical key (the conceptual model has no identifier for this class). */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(length = 5000)
    private String developmentProcess;

    @Column(length = 5000)
    private String attemptedMethods;

    @Column(length = 5000)
    private String challenges;

    @Column(length = 5000)
    private String lessonsLearned;

    @Column(length = 5000)
    private String recommendations;

    @Column(length = 5000)
    private String continuationPoints;

    // includes: exactly one project, record cannot exist without it
    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false, unique = true, updatable = false)
    private Project project;

    public ExperienceRecord() {
    }

    public ExperienceRecord(Project project) {
        this.project = project;
    }

    public String getId() { return id; }

    public String getDevelopmentProcess() { return developmentProcess; }
    public void setDevelopmentProcess(String v) { this.developmentProcess = v; }

    public String getAttemptedMethods() { return attemptedMethods; }
    public void setAttemptedMethods(String v) { this.attemptedMethods = v; }

    public String getChallenges() { return challenges; }
    public void setChallenges(String v) { this.challenges = v; }

    public String getLessonsLearned() { return lessonsLearned; }
    public void setLessonsLearned(String v) { this.lessonsLearned = v; }

    public String getRecommendations() { return recommendations; }
    public void setRecommendations(String v) { this.recommendations = v; }

    public String getContinuationPoints() { return continuationPoints; }
    public void setContinuationPoints(String v) { this.continuationPoints = v; }

    public Project getProject() { return project; }
}