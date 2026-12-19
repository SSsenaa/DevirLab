package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * Domain model class: Bookmark.
 * Attributes: bookmarkId, savedDate.
 *
 * Associations:
 *  - saves     : User    1 -> user
 *  - refers to : Project 1 -> project
 *
 * The database also refuses a second bookmark of the same user for the same project (TASK-33).
 */
@Entity
@Table(name = "bookmarks", uniqueConstraints =
        @UniqueConstraint(name = "uk_bookmark_user_project", columnNames = {"user_id", "project_id"}))
public class Bookmark {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "bookmark_id", nullable = false, updatable = false)
    private String bookmarkId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime savedDate;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    protected Bookmark() {
    }

    public Bookmark(User user, Project project) {
        this.user = user;
        this.project = project;
    }

    @PrePersist
    void onCreate() {
        if (savedDate == null) {
            savedDate = LocalDateTime.now();
        }
    }

    public String getBookmarkId() {
        return bookmarkId;
    }

    public LocalDateTime getSavedDate() {
        return savedDate;
    }

    public User getUser() {
        return user;
    }

    public Project getProject() {
        return project;
    }
}
