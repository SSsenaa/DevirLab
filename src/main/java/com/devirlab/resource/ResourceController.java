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

/**
 * US-13 (TASK-15): the owner adds external resources (repository, demo, documentation, other) to a project.
 * US-14 (TASK-16): only the owner edits and removes them.
 */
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
        return page(model, project, null);
    }

    @PostMapping
    @Transactional
    public String add(@PathVariable String id, @Valid @ModelAttribute("form") ResourceForm form,
                      BindingResult errors, Principal principal, Model model, RedirectAttributes redirect) {
        Project project = ownedProject(id, principal);
        checkUrl(form, errors, project, null);
        if (errors.hasErrors()) {
            return page(model, project, null);
        }
        project.getExternalResources().add(
                new ExternalResource(project, form.title(), form.url(), form.resourceType()));
        project.markUpdated(); // the project's updatedDate is refreshed
        projects.save(project);
        redirect.addFlashAttribute("notice", "“" + form.title() + "” kaynağı eklendi.");
        return "redirect:/my-projects/{id}/resources";
    }

    @GetMapping("/{resourceId}/edit")
    public String edit(@PathVariable String id, @PathVariable String resourceId, Principal principal, Model model) {
        Project project = ownedProject(id, principal);
        ExternalResource resource = resourceOf(project, resourceId);
        model.addAttribute("form", ResourceForm.from(resource));
        return page(model, project, resource);
    }

    @PostMapping("/{resourceId}/edit")
    @Transactional
    public String update(@PathVariable String id, @PathVariable String resourceId,
                         @Valid @ModelAttribute("form") ResourceForm form, BindingResult errors,
                         Principal principal, Model model, RedirectAttributes redirect) {
        Project project = ownedProject(id, principal);
        ExternalResource resource = resourceOf(project, resourceId);
        checkUrl(form, errors, project, resource);
        if (errors.hasErrors()) {
            return page(model, project, resource);
        }
        if (form.equals(ResourceForm.from(resource))) {
            redirect.addFlashAttribute("notice", "Bir değişiklik yapmadın.");
            redirect.addFlashAttribute("noticeKind", "info");
        } else {
            resource.setTitle(form.title());
            resource.setUrl(form.url());
            resource.setResourceType(form.resourceType());
            project.markUpdated();
            projects.save(project);
            redirect.addFlashAttribute("notice", "“" + form.title() + "” kaynağı güncellendi.");
        }
        return "redirect:/my-projects/{id}/resources";
    }

    @PostMapping("/{resourceId}/remove")
    @Transactional
    public String remove(@PathVariable String id, @PathVariable String resourceId, Principal principal,
                         RedirectAttributes redirect) {
        Project project = ownedProject(id, principal);
        ExternalResource resource = resourceOf(project, resourceId);
        project.getExternalResources().remove(resource); // orphanRemoval deletes the row
        project.markUpdated();
        projects.save(project);
        redirect.addFlashAttribute("notice", "“" + resource.getTitle() + "” kaynağı kaldırıldı.");
        return "redirect:/my-projects/{id}/resources";
    }

    /** The address must be a web address that no other resource of the project has; {@code editing} may keep its own. */
    private static void checkUrl(ResourceForm form, BindingResult errors, Project project, ExternalResource editing) {
        if (errors.hasFieldErrors("url")) {
            return;
        }
        if (!form.hasWebAddress()) {
            errors.rejectValue("url", "invalid.url", "http:// veya https:// ile başlayan geçerli bir bağlantı gir.");
        } else if (project.getExternalResources().stream()
                .anyMatch(saved -> saved != editing && saved.getUrl().equals(form.url()))) {
            errors.rejectValue("url", "duplicate.url", "Bu bağlantı projeye zaten eklenmiş.");
        }
    }

    /** One template for both pages; {@code editing} is null on the list page. */
    private static String page(Model model, Project project, ExternalResource editing) {
        model.addAttribute("project", project);
        model.addAttribute("types", ResourceType.values());
        model.addAttribute("editing", editing);
        return "resources/list";
    }

    /** Looks only inside the owned project, so a resource of another project is never found. */
    private static ExternalResource resourceOf(Project project, String resourceId) {
        return project.getExternalResources().stream()
                .filter(resource -> resource.getResourceId().equals(resourceId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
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
