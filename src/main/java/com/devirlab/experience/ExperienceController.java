package com.devirlab.experience;

import com.devirlab.domain.ExperienceRecord;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Objects;
import java.security.Principal;

/** US-15, US-17, US-18: the owner writes the experience record of a project. */
@Controller
@RequestMapping("/my-projects/{id}/experience")
public class ExperienceController {

    private final ProjectRepository projects;
    private final UserRepository users;

    public ExperienceController(ProjectRepository projects, UserRepository users) {
        this.projects = projects;
        this.users = users;
    }

    @GetMapping
    public String form(@PathVariable String id, Principal principal, Model model) {
        Project project = ownedProject(id, principal);
        ExperienceRecord record = project.getExperienceRecord();
        model.addAttribute("form", record == null ? ExperienceForm.empty() : ExperienceForm.from(record));
        model.addAttribute("project", project);
        return "experience/form";
    }

    @PostMapping
    @Transactional
    public String save(@PathVariable String id, @Valid @ModelAttribute("form") ExperienceForm form,
                       BindingResult errors, Principal principal, Model model,
                       RedirectAttributes redirect) {
        Project project = ownedProject(id, principal);
        if (errors.hasErrors()) {
            model.addAttribute("project", project);
            return "experience/form";
        }
        String title = "“" + project.getTitle() + "”";
        ExperienceRecord record = project.getExperienceRecord();
        if (record == null) { // exactly one record per project
            record = new ExperienceRecord(project);
            project.setExperienceRecord(record);
            apply(record, form);
            project.markUpdated();
            projects.save(project);
            redirect.addFlashAttribute("notice", title + " için deneyim kaydı oluşturuldu.");
        } else if (isChanged(record, form)) {
            apply(record, form);
            project.markUpdated(); // the project's updatedDate is refreshed
            projects.save(project);
            redirect.addFlashAttribute("notice", title + " deneyim kaydı güncellendi.");
        } else {
            redirect.addFlashAttribute("notice", "Bir değişiklik yapmadınız.");
            redirect.addFlashAttribute("noticeKind", "info");
        }
        return "redirect:/my-projects";
    }

    private static void apply(ExperienceRecord record, ExperienceForm form) {
        record.setDevelopmentProcess(clean(form.developmentProcess()));
        record.setAttemptedMethods(clean(form.attemptedMethods()));
        record.setChallenges(clean(form.challenges()));
        record.setLessonsLearned(clean(form.lessonsLearned()));
        record.setRecommendations(clean(form.recommendations()));
        record.setContinuationPoints(clean(form.continuationPoints()));
    }

    private static boolean isChanged(ExperienceRecord record, ExperienceForm form) {
        return !Objects.equals(clean(record.getDevelopmentProcess()), clean(form.developmentProcess()))
                || !Objects.equals(clean(record.getAttemptedMethods()), clean(form.attemptedMethods()))
                || !Objects.equals(clean(record.getChallenges()), clean(form.challenges()))
                || !Objects.equals(clean(record.getLessonsLearned()), clean(form.lessonsLearned()))
                || !Objects.equals(clean(record.getRecommendations()), clean(form.recommendations()))
                || !Objects.equals(clean(record.getContinuationPoints()), clean(form.continuationPoints()));
    }

    /** Blank text is stored as null, so "empty" means the same thing everywhere. */
    private static String clean(String s) {
        return s == null || s.isBlank() ? null : ExperienceForm.lineBreaks(s).strip();
    }

    private Project ownedProject(String id, Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        User user = users.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != UserRole.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return projects.findByProjectIdAndOwner(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}