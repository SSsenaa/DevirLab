package com.devirlab.resource;

import com.devirlab.domain.ExternalResource;
import com.devirlab.domain.Project;
import com.devirlab.domain.ResourceType;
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

import java.security.Principal;

/** US-13 (TASK-15): the owner adds external resources (repository, demo, documentation, other) to a project. */
@Controller
@RequestMapping("/my-projects/{id}/resources")
public class ResourceController {

    private final ProjectRepository projects;
    private final UserRepository users;

    public ResourceController(ProjectRepository projects, UserRepository users) {
        this.projects = projects;
        this.users = users;
    }

    @GetMapping
    public String list(@PathVariable String id, Principal principal, Model model) {
        Project project = ownedProject(id, principal);
        model.addAttribute("form", ResourceForm.empty());
        return page(model, project);
    }

    @PostMapping
    @Transactional
    public String add(@PathVariable String id, @Valid @ModelAttribute("form") ResourceForm form,
                      BindingResult errors, Principal principal, Model model, RedirectAttributes redirect) {
        Project project = ownedProject(id, principal);
        if (!errors.hasFieldErrors("url")) {
            if (!form.hasWebAddress()) {
                errors.rejectValue("url", "invalid.url", "http:// veya https:// ile başlayan geçerli bir bağlantı gir.");
            } else if (project.getExternalResources().stream().anyMatch(saved -> saved.getUrl().equals(form.url()))) {
                errors.rejectValue("url", "duplicate.url", "Bu bağlantı projeye zaten eklenmiş.");
            }
        }
        if (errors.hasErrors()) {
            return page(model, project);
        }
        project.getExternalResources().add(
                new ExternalResource(project, form.title(), form.url(), form.resourceType()));
        project.markUpdated(); // the project's updatedDate is refreshed
        projects.save(project);
        redirect.addFlashAttribute("notice", "“" + form.title() + "” kaynağı eklendi.");
        return "redirect:/my-projects/{id}/resources";
    }

    private static String page(Model model, Project project) {
        model.addAttribute("project", project);
        model.addAttribute("types", ResourceType.values());
        return "resources/list";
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
