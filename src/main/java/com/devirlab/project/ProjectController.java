package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.TeamRepository;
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
    private final TeamRepository teams;
    private final CoverImageStorage covers;

    public ProjectController(ProjectRepository projects, AcademicUnitRepository units,
                             CategoryRepository categories, UserRepository users, TeamRepository teams,
                             CoverImageStorage covers) {
        this.projects = projects;
        this.units = units;
        this.categories = categories;
        this.users = users;
        this.teams = teams;
        this.covers = covers;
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
        Project project = new Project();
        project.setOwner(student(principal));
        model.addAttribute("form", ProjectForm.empty());
        return formPage(model, project);
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable String id, Principal principal, Model model) {
        Project project = ownedProject(id, currentUser(principal));
        model.addAttribute("form", ProjectForm.from(project));
        return formPage(model, project);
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
        Team team = null;
        if (!form.teamId().isEmpty()) {
            // US-11: only teams the owner belongs to (or the team already linked) can be selected.
            team = teamOptions(project).stream().filter(option -> option.getTeamId().equals(form.teamId()))
                    .findFirst().orElse(null);
            if (team == null) {
                errors.rejectValue("teamId", "invalid.team", "Listeden üyesi olduğun bir takım seç.");
            }
        }
        User advisor = null;
        if (!form.advisorId().isEmpty()) {
            // US-12: only verified ACADEMIC_ADVISOR accounts can be selected.
            advisor = users.findSelectableAdvisors().stream()
                    .filter(option -> option.getUserId().equals(form.advisorId())).findFirst().orElse(null);
            if (advisor == null) {
                errors.rejectValue("advisorId", "invalid.advisor", "Listeden bir akademik danışman seç.");
            }
        }
        if (form.cover() != null) {
            covers.problem(form.cover()).ifPresent(message -> errors.rejectValue("cover", "invalid.cover", message));
        }
        if (errors.hasErrors()) {
            return formPage(model, project);
        }
        boolean creating = project.getProjectId() == null;
        if (!creating && !isChanged(project, form, unit, category, keywords, team, advisor)) {
            // Nothing is written, so updatedDate stays and the project keeps its place in the list.
            redirect.addFlashAttribute("notice", "Herhangi bir değişiklik yapılmadı.");
            return "redirect:/my-projects";
        }
        project.setTitle(form.title());
        project.setSummary(form.summary());
        project.setPurpose(form.purpose());
        project.setStartDate(form.startDate());
        project.setEndDate(form.endDate());
        project.setAcademicUnit(unit);
        project.setCategory(category);
        project.setTeam(team);
        project.setAdvisor(advisor);
        project.getSupportPrograms().clear();
        project.getSupportPrograms().addAll(form.programs());
        project.getKeywords().clear();
        project.getKeywords().addAll(keywords);
        if (!creating) {
            project.markUpdated(); // Also refresh the date for keyword- or program-only edits.
        }
        updateCover(project, form);
        projects.save(project);
        redirect.addFlashAttribute("notice", creating ? "Proje oluşturuldu." : "Değişiklikler kaydedildi.");
        return "redirect:/my-projects";
    }

    /** US-08: a newly selected image replaces the current cover; otherwise the owner can remove it. */
    private void updateCover(Project project, ProjectForm form) {
        String previous = project.getCoverImageUrl();
        if (form.cover() != null) {
            project.setCoverImageUrl(covers.store(form.cover()));
        } else if (form.removeCover()) {
            project.setCoverImageUrl(null);
        } else {
            return;
        }
        covers.deleteAfterCommit(previous);
    }

    /** True if saving the form would change anything stored for the project. */
    private static boolean isChanged(Project project, ProjectForm form, AcademicUnit unit, Category category,
                                     List<String> keywords, Team team, User advisor) {
        ProjectForm stored = ProjectForm.from(project); // the texts are cleaned like the submitted ones
        return !Objects.equals(stored.title(), form.title())
                || !Objects.equals(stored.summary(), form.summary())
                || !Objects.equals(stored.purpose(), form.purpose())
                || !Objects.equals(project.getStartDate(), form.startDate())
                || !Objects.equals(project.getEndDate(), form.endDate())
                || !Objects.equals(project.getAcademicUnit().getUnitId(), unit.getUnitId())
                || !Objects.equals(project.getCategory().getCategoryId(), category.getCategoryId())
                || !new HashSet<>(project.getSupportPrograms()).equals(new HashSet<>(form.programs()))
                || !List.copyOf(project.getKeywords()).equals(keywords)
                || !Objects.equals(teamId(project.getTeam()), teamId(team))
                || !Objects.equals(userId(project.getAdvisor()), userId(advisor))
                || form.cover() != null
                || form.removeCover() && project.getCoverImageUrl() != null;
    }

    private static String teamId(Team team) {
        return team == null ? null : team.getTeamId();
    }

    private static String userId(User user) {
        return user == null ? null : user.getUserId();
    }

    private static String shorten(String keyword) {
        return keyword.length() <= 40 ? keyword : keyword.substring(0, 40) + "…";
    }

    /** Teams the owner belongs to, plus the team already linked to the project. */
    private List<Team> teamOptions(Project project) {
        List<Team> options = new java.util.ArrayList<>(teams.findByMembersContainingOrderByTeamNameAsc(project.getOwner()));
        Team current = project.getTeam();
        if (current != null && options.stream().noneMatch(team -> team.getTeamId().equals(current.getTeamId()))) {
            options.add(current);
        }
        return options;
    }

    private String formPage(Model model, Project project) {
        model.addAttribute("projectId", project.getProjectId());
        model.addAttribute("coverUrl", project.getCoverImageUrl());
        model.addAttribute("teams", teamOptions(project));
        model.addAttribute("advisors", users.findSelectableAdvisors());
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
