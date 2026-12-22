package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Domain model class: User.
 * Attributes: userId, fullName, email, personalEmail, graduated, role (UserRole), academicTitle [0..1], isVerified.
 *
 * Associations (owned by the other side):
 *  - Project "creates"        -> Project.owner
 *  - Project "advises"        -> Project.advisor
 *  - AccessRequest "submits"  -> AccessRequest.requester
 *  - AccessRequest "evaluates"-> AccessRequest.evaluator
 */
@Entity
@Table(name = "users") // "user" is a reserved word in H2/SQL
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "user_id", nullable = false, updatable = false)
    private String userId;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    // Keep the verified university address as the stable identity for existing sessions and projects.
    @Column(unique = true)
    private String personalEmail;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean graduated;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    /** Optional; only meaningful for ACADEMIC_ADVISOR users. */
    private String academicTitle;

    @Column(name = "is_verified", nullable = false)
    private boolean isVerified = false;

    /**
     * Implementation attribute (not part of the conceptual domain model):
     * BCrypt hash of the password, needed for login (US-02).
     */
    @Column(nullable = false)
    private String passwordHash;

    public User() {
    }

    public User(String fullName, String email, UserRole role) {
        this.fullName = fullName;
        this.email = email;
        this.role = role;
    }

    public String getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getLoginEmail() {
        return personalEmail == null ? email : personalEmail;
    }

    public boolean isGraduated() {
        return graduated;
    }

    public String getProfileLabel() {
        if (isAcademicAdvisor()) return "Akademik danışman";
        return graduated ? "Mezun" : "Mevcut öğrenci";
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public String getAcademicTitle() {
        return academicTitle;
    }

    public void setAcademicTitle(String academicTitle) {
        this.academicTitle = academicTitle;
    }

    public boolean isVerified() {
        return isVerified;
    }

    public void setVerified(boolean verified) {
        this.isVerified = verified;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /** Name with the academic title when there is one, e.g. "Doç. Dr. Mehmet Kaya". */
    public String getTitledName() {
        return academicTitle == null || academicTitle.isBlank() ? fullName : academicTitle.strip() + " " + fullName;
    }

    public boolean isAcademicAdvisor() {
        return role == UserRole.ACADEMIC_ADVISOR;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof User other)) {
            return false;
        }
        return userId != null && userId.equals(other.getUserId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
