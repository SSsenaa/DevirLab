package com.devirlab.visibility;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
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

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

/** US-19: the owner sets the visibility level of a project. */
@Controller
@RequestMapping("/my-projects/{id}/visibility")
public class VisibilityController {

    private static final Map<VisibilityLevel, String> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put(VisibilityLevel.PUBLIC, "Herkese açık");
        LABELS.put(VisibilityLevel.ADU_TEAM_ONLY, "Yalnızca proje takımı (takım üyeleri ve danışman erişim istemeden görür)");
        LABELS.put(VisibilityLevel.APPROVAL_REQUIRED, "Onay gerekli (onaylanana kadar yalnızca temel bilgiler görünür)");
    }

    private final ProjectRepository projects;
    private final UserRepository users;

    public VisibilityController(ProjectRepository projects, UserRepository users) {
        this.projects = projects;
        this.users = users;
    }

    @GetMapping
    public String form(@PathVariable String id, Principal principal, Model model) {
        Project project = ownedProject(id, principal);
        model.addAttribute("form", new VisibilityForm(project.getVisibilityLevel()));
        return page(model, project);
    }

    @PostMapping
    @Transactional
    public String save(@PathVariable String id, @Valid @ModelAttribute("form") VisibilityForm form,
                       BindingResult errors, Principal principal, Model model,
                       RedirectAttributes redirect) {
        Project project = ownedProject(id, principal);
        if (!errors.hasErrors() && form.visibilityLevel() == VisibilityLevel.ADU_TEAM_ONLY && project.getTeam() == null) {
            errors.rejectValue("visibilityLevel", "team.required");
            model.addAttribute("teamError", "Bu seviyeyi seçmek için önce projeyi bir takıma bağla (Projeyi düzenle → Proje takımı).");
        }
        if (errors.hasErrors()) {
            return page(model, project);
        }
        // updatedDate is saved only when the level actually changes
        if (project.getVisibilityLevel() != form.visibilityLevel()) {
            project.getVisibilitySetting().setVisibilityLevel(form.visibilityLevel());
            project.markUpdated();
            projects.save(project);
        }
        redirect.addFlashAttribute("notice", "Görünürlük ayarı kaydedildi.");
        return "redirect:/my-projects";
    }

    private String page(Model model, Project project) {
        model.addAttribute("project", project);
        model.addAttribute("levels", LABELS);
        return "visibility/form";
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