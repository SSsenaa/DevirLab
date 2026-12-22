package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Domain model class: ExternalResource.
 * Attributes: resourceId, title, url, resourceType.
 * Association "contains": a Project has zero or more external resources;
 * a resource belongs to exactly one Project and cannot exist without it.
 */
@Entity
@Table(name = "external_resources")
public class ExternalResource {

    public static final int TITLE_MAX = 255;
    public static final int URL_MAX = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "resource_id", nullable = false, updatable = false)
    private String resourceId;

    @Column(nullable = false, length = TITLE_MAX)
    private String title;

    @Column(nullable = false, length = URL_MAX)
    private String url;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ResourceType resourceType;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    protected ExternalResource() {
    }

    public ExternalResource(Project project, String title, String url, ResourceType resourceType) {
        this.project = project;
        this.title = title;
        this.url = url;
        this.resourceType = resourceType;
    }

    public String getResourceId() {
        return resourceId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public ResourceType getResourceType() {
        return resourceType;
    }

    public void setResourceType(ResourceType resourceType) {
        this.resourceType = resourceType;
    }

    public Project getProject() {
        return project;
    }
}
