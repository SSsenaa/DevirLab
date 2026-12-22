package com.devirlab.project;

import com.devirlab.domain.Project;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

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
        String advisorId) {

    /** Limits shown on the form and checked on save. */
    public static final int TITLE_MAX = 255;
    public static final int TEXT_MAX = 2000;
    public static final int KEYWORD_MAX = 255;

    public ProjectForm {
        programs = programs == null ? List.of() : programs.stream().filter(java.util.Objects::nonNull).distinct().toList();
        teamId = teamId == null ? "" : teamId.strip();
        advisorId = advisorId == null ? "" : advisorId.strip();
    }

    static ProjectForm empty() {
        return new ProjectForm("", "", "", null, null, "", "", "", List.of(), "", "");
    }

    static ProjectForm from(Project project) {
        return new ProjectForm(project.getTitle(), project.getSummary(), project.getPurpose(),
                project.getStartDate(), project.getEndDate(), project.getAcademicUnit().getUnitId(),
                project.getCategory().getCategoryId(), String.join(", ", project.getKeywords()),
                List.copyOf(project.getSupportPrograms()),
                project.getTeam() == null ? "" : project.getTeam().getTeamId(),
                project.getAdvisor() == null ? "" : project.getAdvisor().getUserId());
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
