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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Project type (Category) and competition / support program are separate (review item 2). */
@SpringBootTest
@AutoConfigureMockMvc
class ProjectClassificationTests {
    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;
    @Autowired ProjectCatalog catalog;
    @Autowired TransactionTemplate tx;

    private User owner;

    @BeforeEach
    void setUp() {
        projects.deleteAll();
        users.deleteAll();
        owner = new User("Ayşe Demir", "ayse@adu.edu.tr", UserRole.STUDENT);
        owner.setPasswordHash("unused-by-mock-session");
        owner = users.save(owner);
    }


    private MockHttpServletRequestBuilder form(String... programIds) {
        return post("/my-projects").with(user(owner.getEmail())).with(csrf())
                .param("title", "ESP32 sensör ağı").param("summary", "Kampüste enerji ölçümü")
                .param("purpose", "Enerji kullanımını ölçmek").param("startDate", "2026-02-01")
                .param("unitId", units.findByUnitName("Mühendislik Fakültesi").orElseThrow().getUnitId())
                .param("categoryId", categories.findByCategoryName("Bitirme Projesi").orElseThrow().getCategoryId())
                .param("keywords", "ESP32, IoT")
                .param("_programs", "on")
                .param("programs", programIds.length == 0 ? null : programIds);
    }

    @Test
    void catalogSeparatesProjectTypesFromPrograms() {
        assertThat(categories.findAll()).extracting(Category::getCategoryName)
                .containsAll(ProjectCatalog.PROJECT_TYPES)
                .doesNotContain("TEKNOFEST", "TÜBİTAK 2209-A", "Course Project", "Competition Project");
        assertThat(SupportProgram.labels())
                .containsExactly("BAP", "TEKNOFEST", "TÜBİTAK 2209-A", "TÜBİTAK 2209-B", "Diğer");
    }

    @Test
    void oldCompetitionCategoryIsRenamedInPlace() {
        Category old = categories.findByCategoryName("Bağımsız Proje").orElseThrow();
        old.setCategoryName("Competition Project");
        categories.saveAndFlush(old);
        catalog.run(null);
        assertThat(categories.findById(old.getCategoryId()).orElseThrow().getCategoryName()).isEqualTo("Bağımsız Proje");
        assertThat(categories.findAll()).hasSize(ProjectCatalog.PROJECT_TYPES.size());
    }

    @Test
    void oldRecordIsMergedWhenTheTurkishOneAlreadyExists() throws Exception {
        mvc.perform(form("BAP")).andExpect(redirectedUrl("/my-projects"));
        String projectId = projects.findAll().get(0).getProjectId();
        AcademicUnit legacyUnit = units.saveAndFlush(new AcademicUnit("Faculty of Engineering"));
        Category legacyType = categories.saveAndFlush(new Category("Graduation Project"));
        tx.executeWithoutResult(status -> {
            Project project = projects.findById(projectId).orElseThrow();
            project.setAcademicUnit(legacyUnit);
            project.setCategory(legacyType);
        });
        catalog.run(null);
        assertThat(units.findByUnitName("Faculty of Engineering")).isEmpty();
        assertThat(categories.findByCategoryName("Graduation Project")).isEmpty();
        assertThat(units.findAll()).extracting(AcademicUnit::getUnitName).doesNotHaveDuplicates();
        tx.executeWithoutResult(status -> {
            Project project = projects.findById(projectId).orElseThrow();
            assertThat(project.getAcademicUnit().getUnitName()).isEqualTo("Mühendislik Fakültesi");
            assertThat(project.getCategory().getCategoryName()).isEqualTo("Bitirme Projesi");
        });
        mvc.perform(get("/my-projects/new").with(user(owner.getEmail())))
                .andExpect(content().string(not(containsString("Graduation Project"))));
    }

    @Test
    void competitionProjectKeepsItsCompetitionAsOtherProgram() throws Exception {
        mvc.perform(form("BAP")).andExpect(redirectedUrl("/my-projects"));
        String projectId = projects.findAll().get(0).getProjectId();
        Category legacy = categories.saveAndFlush(new Category(ProjectCatalog.COMPETITION_PROJECT));
        tx.executeWithoutResult(status -> projects.findById(projectId).orElseThrow().setCategory(legacy));
        catalog.run(null);
        assertThat(categories.findByCategoryName(ProjectCatalog.COMPETITION_PROJECT)).isEmpty();
        tx.executeWithoutResult(status -> {
            Project project = projects.findById(projectId).orElseThrow();
            assertThat(project.getCategory().getCategoryName()).isEqualTo("Bağımsız Proje");
            assertThat(project.getSupportPrograms())
                    .containsExactlyInAnyOrder(SupportProgram.BAP, SupportProgram.OTHER);
        });
    }

    @Test
    void formShowsProjectTypeAndOptionalPrograms() throws Exception {
        mvc.perform(get("/my-projects/new").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Proje türü")))
                .andExpect(content().string(containsString("Yarışma / destek programı")))
                .andExpect(content().string(containsString("TÜBİTAK 2209-A")));
    }

    @Test
    void graduationProjectCanAlsoBeA2209AndTeknofestProject() throws Exception {
        mvc.perform(form("TUBITAK_2209_A", "TEKNOFEST")).andExpect(redirectedUrl("/my-projects"));
        tx.executeWithoutResult(status -> {
            Project saved = projects.findAll().get(0);
            assertThat(saved.getCategory().getCategoryName()).isEqualTo("Bitirme Projesi");
            assertThat(saved.getSupportPrograms())
                    .containsExactlyInAnyOrder(SupportProgram.TUBITAK_2209_A, SupportProgram.TEKNOFEST);
        });
        mvc.perform(get("/").param("misafir", "").param("koleksiyon", "kampus"))
                .andExpect(content().string(containsString("class=\"category-tag\">Bitirme Projesi<")))
                .andExpect(content().string(containsString("class=\"program-tag\">TÜBİTAK 2209-A<")))
                .andExpect(content().string(containsString("data-programs=\"")))
                .andExpect(content().string(containsString("<option value=\"BAP\">BAP</option>")));
    }

    @Test
    void programsAreOptionalAndCanBeRemoved() throws Exception {
        mvc.perform(form("BAP")).andExpect(redirectedUrl("/my-projects"));
        Project saved = projects.findAll().get(0);
        // Unticking every box sends only Spring's "_programIds" marker.
        mvc.perform(post("/my-projects/" + saved.getProjectId()).with(user(owner.getEmail())).with(csrf())
                        .param("title", "x").param("summary", "y").param("purpose", "z").param("startDate", "2026-02-01")
                        .param("unitId", saved.getAcademicUnit().getUnitId()).param("categoryId", saved.getCategory().getCategoryId())
                        .param("_programs", "on"))
                .andExpect(redirectedUrl("/my-projects"));
        tx.executeWithoutResult(status -> assertThat(projects.findById(saved.getProjectId()).orElseThrow()
                .getSupportPrograms()).isEmpty());
    }

    @Test
    void unknownProgramIsRejected() throws Exception {
        mvc.perform(form("not-a-program"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Listeden bir yarışma veya destek programı seç.")));
        assertThat(projects.count()).isZero();
    }

    @Test
    void lockedExampleShowsBasicsAndKeywordsButNotDetails() throws Exception {
        String page = mvc.perform(get("/").param("misafir", "").param("koleksiyon", "ornek")).andReturn().getResponse().getContentAsString();
        int start = page.indexOf("data-id=\"ornek-sensor\"");
        String card = page.substring(start, page.indexOf("</article>", start));
        assertThat(card).contains("ESP32 Tabanlı Sensör İzleme Sistemi", "Bitirme Projesi", "TÜBİTAK 2209-A",
                "Mühendislik Fakültesi", "2023", "<li>ESP32</li>", "erişim izni onaylanınca açılır");
        assertThat(card).doesNotContain("Projenin amacı", "Proje sahibi", "Deneyim kaydı");
        int open = page.indexOf("data-id=\"ornek-drone\"");
        assertThat(page.substring(open, page.indexOf("</article>", open)))
                .contains("Projenin amacı", "Deneyim kaydı", "Çıkarılan dersler", "Eylül 2024 – Ağustos 2025");
    }
}
