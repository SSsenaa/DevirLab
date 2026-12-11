package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Controller
@RequestMapping("/my-projects")
public class ProjectController {

    private final ProjectRepository projects;
    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final UserRepository users;

    public ProjectController(ProjectRepository projects, AcademicUnitRepository units,
                             CategoryRepository categories, UserRepository users) {
        this.projects = projects;
        this.units = units;
        this.categories = categories;
        this.users = users;
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        User owner = currentUser(principal);
        model.addAttribute("projects", projects.findByOwnerOrderByUpdatedDateDesc(owner));
        model.addAttribute("canCreate", owner.getRole() == UserRole.STUDENT);
        return "projects/list";
    }

    @GetMapping("/new")
    public String createForm(Principal principal, Model model) {
        student(principal);
        model.addAttribute("form", ProjectForm.empty());
        return formPage(model, null);
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable String id, Principal principal, Model model) {
        Project project = ownedProject(id, currentUser(principal));
        model.addAttribute("form", ProjectForm.from(project));
        return formPage(model, id);
    }

    @PostMapping
    @Transactional
    public String create(@Valid @ModelAttribute("form") ProjectForm form, BindingResult errors,
                         Principal principal, Model model, RedirectAttributes redirect) {
        Project project = new Project();
        project.setOwner(student(principal));
        return save(project, form, errors, model, redirect);
    }

    @PostMapping("/{id}")
    @Transactional
    public String update(@PathVariable String id, @Valid @ModelAttribute("form") ProjectForm form,
                         BindingResult errors, Principal principal, Model model, RedirectAttributes redirect) {
        Project project = ownedProject(id, currentUser(principal));
        return save(project, form, errors, model, redirect);
    }

    private String save(Project project, ProjectForm form, BindingResult errors, Model model,
                        RedirectAttributes redirect) {
        if (form.startDate() != null && form.endDate() != null && form.endDate().isBefore(form.startDate())) {
            errors.rejectValue("endDate", "date.order", "Bitiş tarihi başlangıç tarihinden önce olamaz.");
        }
        List<String> keywords = form.keywordList();
        keywords.stream().filter(keyword -> keyword.length() > ProjectForm.KEYWORD_MAX).findFirst()
                .ifPresent(tooLong -> errors.rejectValue("keywords", "keyword.length",
                        "“" + shorten(tooLong) + "” çok uzun. Her anahtar kelime en fazla "
                                + ProjectForm.KEYWORD_MAX + " karakter olabilir."));
        AcademicUnit unit = null;
        Category category = null;
        if (!errors.hasFieldErrors("unitId")) {
            unit = units.findById(form.unitId()).orElse(null);
            if (unit == null) {
                errors.rejectValue("unitId", "invalid.unit", "Listeden bir fakülte seç.");
            }
        }
        if (!errors.hasFieldErrors("categoryId")) {
            category = categories.findById(form.categoryId()).orElse(null);
            if (category == null) {
                errors.rejectValue("categoryId", "invalid.category", "Listeden bir proje türü seç.");
            }
        }
        if (errors.hasErrors()) {
            return formPage(model, project.getProjectId());
        }
        boolean creating = project.getProjectId() == null;
        if (!creating && !isChanged(project, form, unit, category, keywords)) {
            // Nothing is written, so updatedDate stays and the project keeps its place in the list.
            redirect.addFlashAttribute("notice", "Herhangi bir değişiklik yapılmadı.");
            return "redirect:/my-projects";
        }
        project.setTitle(form.title().strip());
        project.setSummary(form.summary().strip());
        project.setPurpose(form.purpose().strip());
        project.setStartDate(form.startDate());
        project.setEndDate(form.endDate());
        project.setAcademicUnit(unit);
        project.setCategory(category);
        project.getSupportPrograms().clear();
        project.getSupportPrograms().addAll(form.programs());
        project.getKeywords().clear();
        project.getKeywords().addAll(keywords);
        if (!creating) {
            project.markUpdated(); // Also refresh the date for keyword- or program-only edits.
        }
        projects.save(project);
        redirect.addFlashAttribute("notice", creating ? "Proje oluşturuldu." : "Değişiklikler kaydedildi.");
        return "redirect:/my-projects";
    }

    /** True if saving the form would change anything stored for the project. */
    private static boolean isChanged(Project project, ProjectForm form, AcademicUnit unit, Category category,
                                     List<String> keywords) {
        return !Objects.equals(project.getTitle(), form.title().strip())
                || !Objects.equals(project.getSummary(), form.summary().strip())
                || !Objects.equals(project.getPurpose(), form.purpose().strip())
                || !Objects.equals(project.getStartDate(), form.startDate())
                || !Objects.equals(project.getEndDate(), form.endDate())
                || !Objects.equals(project.getAcademicUnit().getUnitId(), unit.getUnitId())
                || !Objects.equals(project.getCategory().getCategoryId(), category.getCategoryId())
                || !new HashSet<>(project.getSupportPrograms()).equals(new HashSet<>(form.programs()))
                || !List.copyOf(project.getKeywords()).equals(keywords);
    }

    private static String shorten(String keyword) {
        return keyword.length() <= 40 ? keyword : keyword.substring(0, 40) + "…";
    }

    private String formPage(Model model, String id) {
        model.addAttribute("projectId", id);
        model.addAttribute("units", units.findAllInTurkishOrder());
        model.addAttribute("categories", categories.findAllInTurkishOrder());
        model.addAttribute("programs", SupportProgram.values());
        return "projects/form";
    }

    private User currentUser(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return users.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private User student(Principal principal) {
        User user = currentUser(principal);
        if (user.getRole() != UserRole.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private Project ownedProject(String id, User owner) {
        return projects.findByProjectIdAndOwner(id, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
