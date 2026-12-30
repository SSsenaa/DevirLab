package com.devirlab.project;

import com.devirlab.domain.Project;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

public record ProjectForm(
        @NotBlank @Size(max = TITLE_MAX) String title,
        @NotBlank @Size(max = TEXT_MAX) String summary,
        @NotBlank @Size(max = TEXT_MAX) String purpose,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @NotBlank String unitId,
        @NotBlank String categoryId,
        String keywords,
        List<SupportProgram> programs,
        String teamId,
        String advisorId,
        MultipartFile cover,
        Boolean removeCover) {

    /** Limits shown on the form and checked on save. */
    public static final int TITLE_MAX = 255;
    public static final int TEXT_MAX = 2000;
    public static final int KEYWORD_MAX = 255;

    public ProjectForm {
        title = clean(title);
        summary = clean(summary);
        purpose = clean(purpose);
        programs = programs == null ? List.of() : programs.stream().filter(java.util.Objects::nonNull).distinct().toList();
        teamId = teamId == null ? "" : teamId.strip();
        advisorId = advisorId == null ? "" : advisorId.strip();
        // US-08: a file input that was left empty is sent as an empty file.
        cover = cover == null || cover.isEmpty() ? null : cover;
        removeCover = Boolean.TRUE.equals(removeCover);
    }

    /**
     * Removes the spaces around a text, so a text of spaces only counts as empty. Browsers count a line break as one
     * character but send two (CR LF); it is kept as one, so the server applies the same limit as the text box.
     */
    private static String clean(String text) {
        return text == null ? null : text.replace("\r\n", "\n").strip();
    }

    static ProjectForm empty() {
        return new ProjectForm("", "", "", null, null, "", "", "", List.of(), "", "", null, false);
    }

    static ProjectForm from(Project project) {
        return new ProjectForm(project.getTitle(), project.getSummary(), project.getPurpose(),
                project.getStartDate(), project.getEndDate(), project.getAcademicUnit().getUnitId(),
                project.getCategory().getCategoryId(), String.join(", ", project.getKeywords()),
                List.copyOf(project.getSupportPrograms()),
                project.getTeam() == null ? "" : project.getTeam().getTeamId(),
                project.getAdvisor() == null ? "" : project.getAdvisor().getUserId(), null, false);
    }

    List<String> keywordList() {
        if (keywords == null) {
            return List.of();
        }
        return Arrays.stream(keywords.split(","))
                .map(String::strip)
                .filter(keyword -> !keyword.isEmpty())
                .distinct()
                .toList();
    }
}
