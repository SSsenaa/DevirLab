package com.devirlab.web;

import com.devirlab.access.AccessControlService;
import com.devirlab.access.ProjectAccess;
import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.project.SupportProgram;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Controller
public class HomeController {
    /** Session flag: the visitor chose "Giriş yapmadan göz at" on the login page. */
    static final String GUEST_BROWSING = "devirlab.guestBrowsing";

    private final ProjectRepository projects;
    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final List<GalleryCard> examples;
    private final boolean previewExamples;
    private final AccessControlService accessControl;
    private final CurrentUserService currentUser;

    public HomeController(ProjectRepository projects, AcademicUnitRepository units,
                          CategoryRepository categories, ObjectMapper mapper,
                          @Value("${devirlab.preview.examples:false}") boolean previewExamples,
                          AccessControlService accessControl, CurrentUserService currentUser) throws IOException {
        this.projects = projects;
        this.units = units;
        this.categories = categories;
        this.previewExamples = previewExamples;
        this.accessControl = accessControl;
        this.currentUser = currentUser;
        try (var input = new ClassPathResource("gallery/examples.json").getInputStream()) {
            examples = mapper.readValue(input, new TypeReference<List<GalleryCard>>() {});
        }
    }

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String home(@RequestParam(defaultValue = "") String koleksiyon,
                       @RequestParam(required = false) String misafir,
                       HttpSession session, Model model) {
        User viewer = currentUser.getCurrentUser().orElse(null);
        // The application opens with the login / registration screen. A visitor who is not
        // logged in sees the gallery only after choosing "Giriş yapmadan göz at" (kept for the session).
        if (!currentUser.isLoggedIn()) {
            if (misafir != null) {
                session.setAttribute(GUEST_BROWSING, Boolean.TRUE);
            } else if (session.getAttribute(GUEST_BROWSING) == null) {
                return "redirect:/login";
            }
        }
        // TASK-23 (US-20): every project is shown as far as the viewer's access allows
        // (FULL = open card, BASIC = locked card with basic information, NONE = not listed).
        List<GalleryCard> campus = new ArrayList<>();
        for (Project project : projects.findAll(Sort.by(Sort.Direction.DESC, "startDate"))) {
            ProjectAccess access = accessControl.resolveAccess(viewer, project);
            if (access != ProjectAccess.NONE) {
                campus.add(GalleryCard.fromProject(project, access == ProjectAccess.BASIC));
            }
        }
        boolean showExamples = switch (koleksiyon) {
            case "ornek" -> true;
            case "kampus" -> false;
            default -> previewExamples || campus.isEmpty();
        };
        List<GalleryCard> cards = showExamples ? examples : campus;
        model.addAttribute("cards", cards);
        model.addAttribute("examples", showExamples);
        model.addAttribute("years", cards.stream().map(GalleryCard::year).distinct().sorted(Comparator.reverseOrder()).toList());
        // The filters use the same lists as the project form.
        model.addAttribute("categories", categories.findAllInTurkishOrder().stream().map(Category::getCategoryName).toList());
        model.addAttribute("programs", SupportProgram.labels());
        model.addAttribute("units", units.findAllInTurkishOrder().stream().map(AcademicUnit::getUnitName).toList());
        return "index";
    }
}
