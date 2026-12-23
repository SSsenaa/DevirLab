package com.devirlab.web;

import com.devirlab.domain.ExperienceRecord;
import com.devirlab.domain.Project;
import com.devirlab.project.CoverImageStorage;
import com.devirlab.project.SupportProgram;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One project in the archive.
 * A locked card (access permission needed) only carries the basic information:
 * title, project type, support programs, year, academic unit and keywords.
 * Summary, purpose, dates, owner, advisor, external resources and experience record stay empty until access is granted.
 */
public record GalleryCard(String id, String title, String summary, String purpose, int year, String period,
                          String category, List<String> programs, String unit, String author, String advisor, String image,
                          List<String> keywords, boolean locked, List<ExperienceItem> experience,
                          List<ResourceItem> resources) {

    /** One filled field of the experience record, e.g. "Çıkarılan dersler". */
    public record ExperienceItem(String label, String text) {}

    /** One external resource of the project (US-13), e.g. "Kaynak kod", its address and "GitHub deposu". */
    public record ResourceItem(String title, String url, String type) {}

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("tr"));

    public GalleryCard {
        programs = programs == null ? List.of() : List.copyOf(programs);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
        experience = experience == null ? List.of() : List.copyOf(experience);
        resources = resources == null ? List.of() : List.copyOf(resources);
        if (locked) {
            summary = purpose = period = author = advisor = "";
            experience = List.of();
            resources = List.of();
        }
        summary = summary == null ? "" : summary;
        purpose = purpose == null ? "" : purpose;
        period = period == null ? "" : period;
        author = author == null ? "" : author;
        advisor = advisor == null ? "" : advisor;
    }

    static GalleryCard fromPublicProject(Project project) {
        return fromProject(project, false);
    }

    /**
     * TASK-23 (US-20): the project as the viewer may see it.
     * locked = true for BASIC access: only the basic information is put on the card.
     */
    static GalleryCard fromProject(Project project, boolean locked) {
        return new GalleryCard(project.getProjectId(), project.getTitle(), project.getSummary(),
                project.getPurpose(), project.getYear(), period(project.getStartDate(), project.getEndDate()),
                project.getCategory().getCategoryName(),
                project.getSupportPrograms().stream().sorted().map(SupportProgram::getLabel).toList(),
                project.getAcademicUnit().getUnitName(), project.getOwner().getFullName(),
                project.getAdvisor() == null ? "" : project.getAdvisor().getTitledName(),
                coverUrl(project.getCoverImageUrl()), List.copyOf(project.getKeywords()), locked,
                locked ? List.of() : experience(project.getExperienceRecord()),
                locked ? List.of() : project.getExternalResources().stream()
                        .map(resource -> new ResourceItem(resource.getTitle(), resource.getUrl(),
                                resource.getResourceType().getLabel())).toList());
    }

    static String period(LocalDate start, LocalDate end) {
        if (start == null) return "";
        return MONTH.format(start) + " – " + (end == null ? "devam ediyor" : MONTH.format(end));
    }

    private static List<ExperienceItem> experience(ExperienceRecord record) {
        List<ExperienceItem> items = new ArrayList<>();
        if (record == null) return items;
        add(items, "Geliştirme süreci", record.getDevelopmentProcess());
        add(items, "Denenen yöntemler", record.getAttemptedMethods());
        add(items, "Karşılaşılan zorluklar", record.getChallenges());
        add(items, "Çıkarılan dersler", record.getLessonsLearned());
        add(items, "Öneriler", record.getRecommendations());
        add(items, "Sonraki adımlar", record.getContinuationPoints());
        return items;
    }

    private static void add(List<ExperienceItem> items, String label, String text) {
        if (text != null && !text.isBlank()) items.add(new ExperienceItem(label, text.strip()));
    }

    private static String coverUrl(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            URI uri = URI.create(value);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null) {
                return uri.toString();
            }
            if (!uri.isAbsolute() && uri.getRawAuthority() == null && (uri.normalize().getPath().startsWith("/images/")
                    || uri.normalize().getPath().startsWith(CoverImageStorage.URL_PREFIX))) {
                return uri.normalize().toString();
            }
        } catch (IllegalArgumentException ignored) {
            // Records with a malformed cover use the standard DevirLab emblem.
        }
        return null;
    }
}
