package com.devirlab.web;

import com.devirlab.domain.Project;

import java.net.URI;
import java.util.List;

public record GalleryCard(String id, String title, String summary, String purpose, int year,
                          String category, String unit, String author, String image,
                          List<String> keywords, boolean locked) {

    static GalleryCard fromPublicProject(Project project) {
        return new GalleryCard(project.getProjectId(), project.getTitle(), project.getSummary(),
                project.getPurpose(), project.getYear(), project.getCategory().getCategoryName(),
                project.getAcademicUnit().getUnitName(), project.getOwner().getFullName(),
                coverUrl(project.getCoverImageUrl()), List.copyOf(project.getKeywords()), false);
    }

    private static String coverUrl(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            URI uri = URI.create(value);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null) {
                return uri.toString();
            }
            if (!uri.isAbsolute() && uri.getRawAuthority() == null && uri.normalize().getPath().startsWith("/images/")) {
                return uri.normalize().toString();
            }
        } catch (IllegalArgumentException ignored) {
            // Records with a malformed cover use the standard DevirLab emblem.
        }
        return null;
    }
}
