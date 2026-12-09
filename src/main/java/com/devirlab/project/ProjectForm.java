package com.devirlab.project;

import com.devirlab.domain.Project;
import com.devirlab.domain.SupportProgram;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

public record ProjectForm(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 2000) String summary,
        @NotBlank @Size(max = 2000) String purpose,
        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @NotBlank String unitId,
        @NotBlank String categoryId,
        String keywords,
        List<String> programIds) {

    public ProjectForm {
        programIds = programIds == null ? List.of() : List.copyOf(programIds);
    }

    static ProjectForm empty() {
        return new ProjectForm("", "", "", null, null, "", "", "", List.of());
    }

    static ProjectForm from(Project project) {
        return new ProjectForm(project.getTitle(), project.getSummary(), project.getPurpose(),
                project.getStartDate(), project.getEndDate(), project.getAcademicUnit().getUnitId(),
                project.getCategory().getCategoryId(), String.join(", ", project.getKeywords()),
                project.getSupportPrograms().stream().map(SupportProgram::getProgramId).toList());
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
