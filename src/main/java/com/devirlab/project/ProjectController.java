package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.SupportProgram;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.SupportProgramRepository;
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
import java.util.List;

@Controller
@RequestMapping("/my-projects")
public class ProjectController {

    private final ProjectRepository projects;
    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final SupportProgramRepository programs;
    private final UserRepository users;

    public ProjectController(ProjectRepository projects, AcademicUnitRepository units,
                             CategoryRepository categories, SupportProgramRepository programs,
                             UserRepository users) {
        this.projects = projects;
        this.units = units;
        this.categories = categories;
        this.programs = programs;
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
        if (keywords.stream().anyMatch(keyword -> keyword.length() > 255)) {
            errors.rejectValue("keywords", "keyword.length", "Her anahtar kelime en fazla 255 karakter olabilir.");
        }
        AcademicUnit unit = null;
        Category category = null;
        if (!errors.hasFieldErrors("unitId")) {
            unit = units.findById(form.unitId()).orElse(null);
            if (unit == null) {
                errors.rejectValue("unitId", "invalid.unit", "Listeden bir akademik birim seç.");
            }
        }
        if (!errors.hasFieldErrors("categoryId")) {
            category = categories.findById(form.categoryId()).orElse(null);
            if (category == null) {
                errors.rejectValue("categoryId", "invalid.category", "Listeden bir proje türü seç.");
            }
        }
        List<String> programIds = form.programIds().stream().distinct().toList();
        List<SupportProgram> selectedPrograms = programs.findAllById(programIds);
        if (selectedPrograms.size() != programIds.size()) {
            errors.rejectValue("programIds", "invalid.program", "Listeden bir yarışma veya destek programı seç.");
        }
        if (errors.hasErrors()) {
            return formPage(model, project.getProjectId());
        }
        boolean creating = project.getProjectId() == null;
        project.setTitle(form.title().strip());
        project.setSummary(form.summary().strip());
        project.setPurpose(form.purpose().strip());
        project.setStartDate(form.startDate());
        project.setEndDate(form.endDate());
        project.setAcademicUnit(unit);
        project.setCategory(category);
        project.getSupportPrograms().clear();
        project.getSupportPrograms().addAll(selectedPrograms);
        project.getKeywords().clear();
        project.getKeywords().addAll(keywords);
        if (!creating) {
            project.markUpdated(); // Also refresh the date for keyword-only edits.
        }
        projects.save(project);
        redirect.addFlashAttribute("notice", creating ? "Proje oluşturuldu." : "Değişiklikler kaydedildi.");
        return "redirect:/my-projects";
    }

    private String formPage(Model model, String id) {
        model.addAttribute("projectId", id);
        model.addAttribute("units", units.findAllInTurkishOrder());
        model.addAttribute("categories", categories.findAllInTurkishOrder());
        model.addAttribute("programs", programs.findAllInTurkishOrder());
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
