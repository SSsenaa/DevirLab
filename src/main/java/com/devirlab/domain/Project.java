package com.devirlab.domain;

import com.devirlab.project.SupportProgram;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Domain model class: Project.
 * Attributes: projectId, title, summary, purpose, startDate, endDate [0..1], /year (derived),
 * keywords [0..*], coverImageUrl [0..1], createdDate, updatedDate.
 * Implementation addition: supportPrograms [0..*] (TEKNOFEST, TÜBİTAK 2209-A, ...), kept apart from
 * Category (the project type). Like keywords, it is a list of values, not a separate class.
 *
 * Associations used by user and access control (US-20):
 *  - creates     : User (owner)        1 -> owner
 *  - belongs to  : AcademicUnit        1 -> academicUnit
 *  - classifies  : Category            1 -> category (project type, e.g. Bitirme Projesi)
 *  - has         : VisibilitySetting   1 -> visibilitySetting
 *  - develops    : Team                0..1 -> team (US-11; its members may read ADU_TEAM_ONLY projects)
 *  - advises     : User (advisor)      0..1 -> advisor (US-12; reads the project without an access request)
 *  - contains    : ExternalResource    0..* -> externalResources (US-13)
 */
@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "project_id", nullable = false, updatable = false)
    private String projectId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 2000)
    private String summary;

    @Column(nullable = false, length = 2000)
    private String purpose;

    @Column(nullable = false)
    private LocalDate startDate;

    private LocalDate endDate;

    @ElementCollection
    @CollectionTable(name = "project_keywords", joinColumns = @JoinColumn(name = "project_id"))
    @Column(name = "keyword")
    private List<String> keywords = new ArrayList<>();

    private String coverImageUrl;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @Column(nullable = false)
    private LocalDateTime updatedDate;

    // creates: exactly one owner
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    // belongs to: exactly one academic unit
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id", nullable = false)
    private AcademicUnit academicUnit;

    // classifies: exactly one category
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    // develops: at most one team (US-11)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    // advises: at most one academic advisor (US-12)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "advisor_id")
    private User advisor;

    // zero or more competition / support programs (stored like keywords)
    @ElementCollection
    @CollectionTable(name = "project_support_programs", joinColumns = @JoinColumn(name = "project_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "program", length = 40)
    private Set<SupportProgram> supportPrograms = new LinkedHashSet<>();

    // has: exactly one visibility setting (default PUBLIC until the owner changes it, US-19)
    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, optional = false)
    @JoinColumn(name = "visibility_setting_id", nullable = false, unique = true)
    private VisibilitySetting visibilitySetting = new VisibilitySetting(VisibilityLevel.PUBLIC);

    // includes: exactly one experience record (created when the owner first writes it, US-15)
    @OneToOne(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private ExperienceRecord experienceRecord;

    // contains: zero or more external resources, which cannot exist without the project (US-13)
    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("title")
    private List<ExternalResource> externalResources = new ArrayList<>();

    public Project() {
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdDate = now;
        this.updatedDate = now;
    }

    @PreUpdate
    public void markUpdated() {
        this.updatedDate = LocalDateTime.now();
    }

    /** Derived attribute /year: taken from the start date. */
    @Transient
    public Integer getYear() {
        return startDate == null ? null : startDate.getYear();
    }

    public String getProjectId() {
        return projectId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public List<String> getKeywords() {
        return keywords;
    }

    public void setKeywords(List<String> keywords) {
        this.keywords = keywords;
    }

    public String getCoverImageUrl() {
        return coverImageUrl;
    }

    public void setCoverImageUrl(String coverImageUrl) {
        this.coverImageUrl = coverImageUrl;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public LocalDateTime getUpdatedDate() {
        return updatedDate;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public AcademicUnit getAcademicUnit() {
        return academicUnit;
    }

    public void setAcademicUnit(AcademicUnit academicUnit) {
        this.academicUnit = academicUnit;
    }

    public Set<SupportProgram> getSupportPrograms() {
        return supportPrograms;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public User getAdvisor() {
        return advisor;
    }

    public void setAdvisor(User advisor) {
        this.advisor = advisor;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public ExperienceRecord getExperienceRecord() {
      return experienceRecord;
    }

    public void setExperienceRecord(ExperienceRecord experienceRecord) {
      this.experienceRecord = experienceRecord;
    }

    public List<ExternalResource> getExternalResources() {
        return externalResources;
    }

    public VisibilitySetting getVisibilitySetting() {
        return visibilitySetting;
    }

    public void setVisibilitySetting(VisibilitySetting visibilitySetting) {
        this.visibilitySetting = visibilitySetting;
    }

    /** Shortcut for visibilitySetting.visibilityLevel. */
    @Transient
    public VisibilityLevel getVisibilityLevel() {
        return visibilitySetting == null ? null : visibilitySetting.getVisibilityLevel();
    }

    public boolean isOwnedBy(User user) {
        return user != null && owner != null
                && owner.getUserId() != null
                && owner.getUserId().equals(user.getUserId());
    }

    public boolean isAdvisedBy(User user) {
        return user != null && advisor != null
                && advisor.getUserId() != null
                && advisor.getUserId().equals(user.getUserId());
    }
}
