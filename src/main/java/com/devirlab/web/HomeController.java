package com.devirlab.web;

import com.devirlab.access.AccessControlService;
import com.devirlab.access.ProjectAccess;
import com.devirlab.auth.CurrentUserService;
import com.devirlab.bookmark.BookmarkService;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Controller
public class HomeController {
    private final ProjectRepository projects;
    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final List<GalleryCard> examples;
    private final boolean previewExamples;
    private final AccessControlService accessControl;
    private final CurrentUserService currentUser;
    private final BookmarkService bookmarks;

    public HomeController(ProjectRepository projects, AcademicUnitRepository units,
                          CategoryRepository categories, ObjectMapper mapper,
                          @Value("${devirlab.preview.examples:false}") boolean previewExamples,
                          AccessControlService accessControl, CurrentUserService currentUser,
                          BookmarkService bookmarks) throws IOException {
        this.projects = projects;
        this.units = units;
        this.categories = categories;
        this.previewExamples = previewExamples;
        this.accessControl = accessControl;
        this.currentUser = currentUser;
        this.bookmarks = bookmarks;
        try (var input = new ClassPathResource("gallery/examples.json").getInputStream()) {
            examples = mapper.readValue(input, new TypeReference<List<GalleryCard>>() {});
        }
    }

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String home(@RequestParam(defaultValue = "") String koleksiyon,
                       @RequestParam(name = "q", defaultValue = "") String q, Model model) {
        // TASK-23 (US-20): every project is shown as far as the viewer's access allows
        // (FULL = open card, BASIC = locked card with basic information, NONE = not listed).
        User viewer = currentUser.getCurrentUser().orElse(null);
        if (viewer == null && !"kampus".equals(koleksiyon) && !"ornek".equals(koleksiyon)) {
            return "redirect:/login";
        }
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
        List<GalleryCard> collection = showExamples ? examples : campus;
        // TASK-28 / TASK-29 (US-25): search over title, summary and keywords
        String query = q.strip();
        if (query.length() > 100) {
            query = query.substring(0, 100);
        }
        List<GalleryCard> cards = ProjectSearch.filter(collection, query);
        List<GalleryCard> other = showExamples ? campus : examples;
        model.addAttribute("collectionName", showExamples ? "Örnek koleksiyon" : "Kampüs arşivi");
        model.addAttribute("collectionKey", showExamples ? "ornek" : "kampus");
        model.addAttribute("collectionEmpty", collection.isEmpty());
        model.addAttribute("campusEmpty", campus.isEmpty());
        model.addAttribute("otherMatches", query.isEmpty() ? 0 : ProjectSearch.filter(other, query).size());
        model.addAttribute("collectionIn", showExamples ? "Örnek koleksiyonda" : "Kampüs arşivinde");
        model.addAttribute("otherCollectionIn", showExamples ? "Kampüs arşivinde" : "Örnek koleksiyonda");
        model.addAttribute("otherCollection", showExamples ? "kampus" : "ornek");
        model.addAttribute("cards", cards);
        model.addAttribute("query", query);
        model.addAttribute("examples", showExamples);
        model.addAttribute("savedProjectIds", bookmarks.savedProjectIds(viewer));
        model.addAttribute("years", collection.stream().map(GalleryCard::year).distinct().sorted(Comparator.reverseOrder()).toList());
        // The filters use the same lists as the project form.
        model.addAttribute("categories", categories.findAllInTurkishOrder().stream().map(Category::getCategoryName).toList());
        model.addAttribute("programs", SupportProgram.labels());
        model.addAttribute("units", units.findAllInTurkishOrder().stream().map(AcademicUnit::getUnitName).toList());
        return "index";
    }

    @GetMapping("/examples/{id}")
    public String exampleDetail(@PathVariable("id") String id, Model model) {
        GalleryCard card = examples.stream()
                .filter(example -> id.equals(example.id()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        model.addAttribute("card", card);
        model.addAttribute("exampleDetail", true);
        return "projects/detail";
    }
}
