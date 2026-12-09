package com.devirlab.web;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.SupportProgram;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.SupportProgramRepository;
import com.devirlab.repository.ProjectRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;

@Controller
public class HomeController {
    private final ProjectRepository projects;
    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final SupportProgramRepository programs;
    private final List<GalleryCard> examples;
    private final boolean previewExamples;

    public HomeController(ProjectRepository projects, AcademicUnitRepository units,
                          CategoryRepository categories, SupportProgramRepository programs, ObjectMapper mapper,
                          @Value("${devirlab.preview.examples:false}") boolean previewExamples) throws IOException {
        this.projects = projects;
        this.units = units;
        this.categories = categories;
        this.programs = programs;
        this.previewExamples = previewExamples;
        try (var input = new ClassPathResource("gallery/examples.json").getInputStream()) {
            examples = mapper.readValue(input, new TypeReference<List<GalleryCard>>() {});
        }
    }

    @GetMapping("/")
    @Transactional(readOnly = true)
    public String home(@RequestParam(defaultValue = "") String koleksiyon, Model model) {
        var published = projects.findByVisibilitySettingVisibilityLevelOrderByStartDateDesc(VisibilityLevel.PUBLIC);
        boolean showExamples = switch (koleksiyon) {
            case "ornek" -> true;
            case "kampus" -> false;
            default -> previewExamples || published.isEmpty();
        };
        List<GalleryCard> cards = showExamples ? examples : published.stream()
                .map(GalleryCard::fromPublicProject).toList();
        model.addAttribute("cards", cards);
        model.addAttribute("examples", showExamples);
        model.addAttribute("years", cards.stream().map(GalleryCard::year).distinct().sorted(Comparator.reverseOrder()).toList());
        // The filters use the same lists as the project form.
        model.addAttribute("categories", categories.findAllInTurkishOrder().stream().map(Category::getCategoryName).toList());
        model.addAttribute("programs", programs.findAllInTurkishOrder().stream().map(SupportProgram::getProgramName).toList());
        model.addAttribute("units", units.findAllInTurkishOrder().stream().map(AcademicUnit::getUnitName).toList());
        return "index";
    }
}
