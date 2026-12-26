package com.devirlab.project;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import com.devirlab.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProjectManagementTests {
    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;

    private User owner;
    private String unitId;
    private String categoryId;

    @BeforeEach
    void setUp() {
        projects.deleteAll();
        users.deleteAll();
        owner = addUser("student@adu.edu.tr", UserRole.STUDENT);
        unitId = units.findByUnitName("Mühendislik Fakültesi").orElseThrow().getUnitId();
        categoryId = categories.findByCategoryName("Bitirme Projesi").orElseThrow().getCategoryId();
    }

    private User addUser(String email, UserRole role) {
        User account = new User("Test user", email, role);
        account.setPasswordHash("unused-by-mock-session");
        return users.save(account);
    }

    private MockHttpServletRequestBuilder form(String path, User actor) {
        return post(path).with(user(actor.getEmail())).with(csrf())
                .param("title", "Sensor network").param("summary", "A campus sensor study")
                .param("purpose", "Measure energy use").param("startDate", "2026-11-27")
                .param("unitId", unitId).param("categoryId", categoryId);
    }

    private Project createProject() throws Exception {
        mvc.perform(form("/my-projects", owner))
                .andExpect(redirectedUrl("/my-projects"));
        return projects.findAll().get(0);
    }

    @Test
    void studentCanOpenFormFromPersonalProjectList() throws Exception {
        mvc.perform(get("/my-projects").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Henüz projen yok.")))
                .andExpect(content().string(containsString("href=\"/my-projects/new\"")));
        mvc.perform(get("/my-projects/new").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mühendislik Fakültesi")))
                .andExpect(content().string(containsString("Bitirme Projesi")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void creatingStoresTheSessionUserClassificationAndDerivedDates() throws Exception {
        Project saved = createProject();
        assertThat(saved.getOwner().getUserId()).isEqualTo(owner.getUserId());
        assertThat(saved.getAcademicUnit().getUnitId()).isEqualTo(unitId);
        assertThat(saved.getCategory().getCategoryId()).isEqualTo(categoryId);
        assertThat(saved.getYear()).isEqualTo(2026);
        assertThat(saved.getEndDate()).isNull();
        assertThat(saved.getCreatedDate()).isNotNull();
        assertThat(saved.getUpdatedDate()).isEqualTo(saved.getCreatedDate());
        mvc.perform(get("/my-projects").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("Sensor network")));
    }

    @Test
    void projectCardShowsFourActionsInTheFooter() throws Exception {
        Project saved = createProject();
        String base = "/my-projects/" + saved.getProjectId();

        mvc.perform(get("/my-projects").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("my-project-footer")))
                .andExpect(content().string(containsString("my-project-actions")))
                .andExpect(content().string(containsString("Mühendislik Fakültesi")))
                .andExpect(content().string(containsString("href=\"" + base + "/edit\"")))
                .andExpect(content().string(containsString(">Projeyi düzenle</a>")))
                .andExpect(content().string(not(containsString(">" + "Deneyim kaydı" + "</a>"))))
                .andExpect(content().string(not(containsString(">" + "Kaynaklar" + "</a>"))))
                .andExpect(content().string(not(containsString(">" + "Görünürlük" + "</a>"))));
    }

    @Test
    void ownerCanNavigateAllEditSections() throws Exception {
        Project saved = createProject();
        String base = "/my-projects/" + saved.getProjectId();
        String general = base + "/edit";
        String experience = base + "/experience";
        String resources = base + "/resources";
        String visibility = base + "/visibility";

        mvc.perform(get(general).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-current=\"page\">Genel bilgiler</a>")))
                .andExpect(content().string(containsString("href=\"" + experience + "\"")));
        mvc.perform(get(experience).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-current=\"page\">Deneyim kaydı</a>")))
                .andExpect(content().string(containsString("href=\"" + general + "\"")))
                .andExpect(content().string(containsString("href=\"" + resources + "\"")))
                .andExpect(content().string(containsString("href=\"" + visibility + "\"")));
        mvc.perform(get(resources).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-current=\"page\">Kaynaklar</a>")))
                .andExpect(content().string(containsString("href=\"" + general + "\"")));
        mvc.perform(get(visibility).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-current=\"page\">Görünürlük</a>")))
                .andExpect(content().string(containsString("href=\"" + general + "\"")));

        mvc.perform(get("/my-projects/new").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("project-edit-nav"))));
    }

    @Test
    void onlyTheOwnerCanListOrEditTheProject() throws Exception {
        Project saved = createProject();
        User other = addUser("other@adu.edu.tr", UserRole.STUDENT);
        String path = "/my-projects/" + saved.getProjectId();
        mvc.perform(get("/my-projects").with(user(other.getEmail())))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("Sensor network"))));
        mvc.perform(get(path + "/edit").with(user(other.getEmail()))).andExpect(status().isNotFound());
        mvc.perform(form(path, other).param("keywords", "other")).andExpect(status().isNotFound());
        assertThat(projects.findById(saved.getProjectId()).orElseThrow().getUpdatedDate())
                .isEqualTo(saved.getUpdatedDate());
    }

    @Test
    void ownerCanChangeAndClearOnlyKeywordsAndRefreshUpdatedDate() throws Exception {
        Project saved = createProject();
        TestClock.waitForNextTick();
        String path = "/my-projects/" + saved.getProjectId();
        mvc.perform(form(path, owner).param("keywords", " sensors, energy, , sensors "))
                .andExpect(redirectedUrl("/my-projects"));
        Project updated = projects.findById(saved.getProjectId()).orElseThrow();
        assertThat(updated.getUpdatedDate()).isAfter(saved.getUpdatedDate());
        assertThat(updated.getCreatedDate()).isEqualTo(saved.getCreatedDate());
        mvc.perform(get(path + "/edit").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(model().attribute("form", new ProjectForm("Sensor network", "A campus sensor study",
                        "Measure energy use", LocalDate.parse("2026-11-27"), null, unitId, categoryId, "sensors, energy", List.of(), "", "", null, false)));
        mvc.perform(form(path, owner)).andExpect(redirectedUrl("/my-projects"));
        mvc.perform(get(path + "/edit").with(user(owner.getEmail())))
                .andExpect(content().string(not(containsString("sensors, energy"))));
    }

    @Test
    void savingWithoutChangesKeepsTheUpdatedDate() throws Exception {
        Project saved = createProject();
        mvc.perform(form("/my-projects/" + saved.getProjectId(), owner))
                .andExpect(redirectedUrl("/my-projects"))
                .andExpect(flash().attribute("notice", "Herhangi bir değişiklik yapılmadı."));
        assertThat(projects.findById(saved.getProjectId()).orElseThrow().getUpdatedDate())
                .isEqualTo(saved.getUpdatedDate());
    }

    @Test
    void tooLongKeywordIsNamedInTheError() throws Exception {
        Project saved = createProject();
        String tooLong = "b".repeat(256);
        mvc.perform(form("/my-projects/" + saved.getProjectId(), owner).param("keywords", "sensors, " + tooLong))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("“" + "b".repeat(40) + "…” çok uzun.")))
                .andExpect(content().string(containsString("en fazla 255 karakter olabilir.")));
    }

    @Test
    void formNamesTheFacultyFieldAndShowsLengthLimits() throws Exception {
        mvc.perform(get("/my-projects/new").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("<label for=\"unitId\">Fakülte</label>")))
                .andExpect(content().string(not(containsString("Akademik birim"))))
                .andExpect(content().string(containsString("Özet <span>(en fazla 2.000 karakter)</span>")))
                .andExpect(content().string(containsString("Amaç <span>(en fazla 2.000 karakter)</span>")))
                .andExpect(content().string(containsString("Her biri en fazla 255 karakter olabilir.")));
    }

    @Test
    void ownerCanEditDatesContentAndClassification() throws Exception {
        Project saved = createProject();
        String path = "/my-projects/" + saved.getProjectId();
        String newCategory = categories.findByCategoryName("Ders Projesi").orElseThrow().getCategoryId();
        String newUnit = units.findByUnitName("Eğitim Fakültesi").orElseThrow().getUnitId();
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("title", "Updated").param("summary", "Updated summary").param("purpose", "New goal")
                        .param("startDate", "2027-01-01").param("endDate", "2027-01-01")
                        .param("unitId", newUnit).param("categoryId", newCategory))
                .andExpect(redirectedUrl("/my-projects"));
        Project updated = projects.findById(saved.getProjectId()).orElseThrow();
        assertThat(updated.getYear()).isEqualTo(2027);
        assertThat(updated.getEndDate()).isEqualTo(updated.getStartDate());
        assertThat(updated.getTitle()).isEqualTo("Updated");
        assertThat(updated.getCategory().getCategoryId()).isEqualTo(newCategory);
        assertThat(updated.getAcademicUnit().getUnitId()).isEqualTo(newUnit);
    }

    @Test
    void campusGalleryFollowsAccessRulesAndKeepsExamplesSeparate() throws Exception {
        Project saved = createProject();
        saved.setCoverImageUrl("https://example.org/cover.jpg");
        projects.save(saved);
        // TASK-23 (US-20): a visitor sees a PUBLIC project as a locked card with basic information only.
        mvc.perform(get("/").param("koleksiyon", "kampus"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Sensor network")))
                .andExpect(content().string(containsString("https://example.org/cover.jpg")))
                .andExpect(content().string(not(containsString("Measure energy use"))))
                .andExpect(content().string(not(containsString("Otonom Tarım İHA’sı"))));
        // ADU_TEAM_ONLY is not listed for visitors at all.
        saved.getVisibilitySetting().setVisibilityLevel(VisibilityLevel.ADU_TEAM_ONLY);
        projects.save(saved);
        mvc.perform(get("/").param("koleksiyon", "kampus"))
                .andExpect(content().string(not(containsString("Sensor network"))))
                .andExpect(content().string(not(containsString("Measure energy use"))));
        // APPROVAL_REQUIRED shows only the basic information until access is approved.
        saved.getVisibilitySetting().setVisibilityLevel(VisibilityLevel.APPROVAL_REQUIRED);
        projects.save(saved);
        mvc.perform(get("/").param("koleksiyon", "kampus"))
                .andExpect(content().string(containsString("Sensor network")))
                .andExpect(content().string(not(containsString("Measure energy use"))));
        mvc.perform(get("/").param("koleksiyon", "ornek"))
                .andExpect(content().string(containsString("Otonom Tarım İHA’sı")))
                .andExpect(content().string(containsString("Örnek projeler")));
    }

    @Test
    void invalidEditKeepsExistingValuesAndReturnsErrorsOnTheForm() throws Exception {
        Project saved = createProject();
        mvc.perform(form("/my-projects/" + saved.getProjectId(), owner)
                        .param("endDate", "2025-12-01").param("keywords", "a".repeat(256)))
                .andExpect(status().isOk()).andExpect(view().name("projects/form"))
                .andExpect(model().attributeHasFieldErrors("form", "endDate", "keywords"))
                .andExpect(content().string(containsString("Sensor network")));
        Project unchanged = projects.findById(saved.getProjectId()).orElseThrow();
        assertThat(unchanged.getEndDate()).isNull();
        assertThat(unchanged.getUpdatedDate()).isEqualTo(saved.getUpdatedDate());
    }

    @Test
    void requiredValuesAndUnknownClassificationsAreRejected() throws Exception {
        mvc.perform(post("/my-projects").with(user(owner.getEmail())).with(csrf())
                        .param("title", "   ").param("unitId", "missing").param("categoryId", "missing"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "title", "summary", "purpose",
                        "startDate", "unitId", "categoryId"))
                .andExpect(content().string(containsString("Bu alan zorunludur.")))
                .andExpect(content().string(containsString("Başlangıç tarihi zorunludur.")))
                .andExpect(content().string(not(containsString("must not be"))));
        assertThat(projects.count()).isZero();
    }

    @Test
    void malformedDateIsAFormError() throws Exception {
        mvc.perform(form("/my-projects", owner).param("endDate", "not-a-date"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form", "endDate"));
        assertThat(projects.count()).isZero();
    }

    @Test
    void creationRequiresASignedInStudent() throws Exception {
        // Since TASK-03, visitors are sent to the login page before they reach the project pages.
        mvc.perform(get("/my-projects")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(post("/my-projects").with(csrf())).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        User advisor = addUser("advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        mvc.perform(form("/my-projects", advisor)).andExpect(status().isForbidden());
        assertThat(projects.count()).isZero();
    }

    @Test
    void ownerCanSaveAndReopenExperienceRecord() throws Exception {
        Project project = createProject();
        String path = "/my-projects/" + project.getProjectId() + "/experience";

        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("developmentProcess", "Prototipi iki aşamada geliştirdik.")
                        .param("attemptedMethods", "İki sensör modeli denedik.")
                        .param("challenges", "Kalibrasyon uzun sürdü."))
                .andExpect(redirectedUrl("/my-projects"));

        String html = mvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String decodedHtml = org.springframework.web.util.HtmlUtils.htmlUnescape(html);
        assertThat(decodedHtml).contains(
                "Prototipi iki aşamada geliştirdik.",
                "İki sensör modeli denedik.",
                "Kalibrasyon uzun sürdü.");
    }

    @Test
    void ownerCanAddLessonsAndRecommendationsLater() throws Exception {
        Project project = createProject();
        String path = "/my-projects/" + project.getProjectId() + "/experience";
        String process = "Önce prototipi kurduk.";
        String lesson = "Kalibrasyonu erken yapmak zaman kazandırdı.";
        String recommendation = "Her ölçümden önce sensörü kontrol edin.";

        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("developmentProcess", process))
                .andExpect(redirectedUrl("/my-projects"));
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("developmentProcess", process)
                        .param("lessonsLearned", lesson)
                        .param("recommendations", recommendation))
                .andExpect(redirectedUrl("/my-projects"));

        String html = mvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String decodedHtml = org.springframework.web.util.HtmlUtils.htmlUnescape(html);
        assertThat(decodedHtml).contains(process, lesson, recommendation);
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getExperienceRecord()).isNotNull();
    }

    @Test
    void onlyTheOwnerCanOpenOrSaveTheExperienceRecord() throws Exception {
        Project project = createProject();
        User other = addUser("other@adu.edu.tr", UserRole.STUDENT);
        String path = "/my-projects/" + project.getProjectId() + "/experience";

        mvc.perform(get(path).with(user(other.getEmail()))).andExpect(status().isNotFound());
        mvc.perform(post(path).with(user(other.getEmail())).with(csrf())
                .param("developmentProcess", "x")).andExpect(status().isNotFound());
        // Since TASK-03, visitors are sent to the login page before they reach the project pages.
        mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void myProjectsLinkIsShownToStudentsButNotToAdvisors() throws Exception {
        User advisor = addUser("advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        mvc.perform(get("/").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/my-projects\"")));
        mvc.perform(get("/").with(user(advisor.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("href=\"/my-projects\""))));
    }
}
