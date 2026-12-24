package com.devirlab.web;

import com.devirlab.domain.ExperienceRecord;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjectDetailTests {
    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;

    private User owner;
    private User viewer;
    private Project project;

    @BeforeEach
    void setUp() {
        owner = addUser("owner@stu.adu.edu.tr");
        viewer = addUser("viewer@stu.adu.edu.tr");
        Project created = new Project();
        created.setTitle("Sensor network");
        created.setSummary("A campus sensor study");
        created.setPurpose("Measure energy use");
        created.setStartDate(LocalDate.of(2026, 11, 27));
        created.setOwner(owner);
        created.setAcademicUnit(units.findByUnitName("Mühendislik Fakültesi").orElseThrow());
        created.setCategory(categories.findByCategoryName("Bitirme Projesi").orElseThrow());
        ExperienceRecord record = new ExperienceRecord(created);
        record.setLessonsLearned("Kalibrasyonu erken yapın.");
        created.setExperienceRecord(record);
        project = projects.save(created);
    }

    private User addUser(String email) {
        User account = new User("Test user", email, UserRole.STUDENT);
        account.setPasswordHash("unused-by-mock-session");
        return users.save(account);
    }

    private void setLevel(VisibilityLevel level) {
        project.getVisibilitySetting().setVisibilityLevel(level);
        project = projects.save(project);
    }

    private static void assertGalleryTitleLink(String html, String path) {
        String anchor = "<a\\b(?=[^>]*\\sclass=\"[^\"]*\\bcard-title\\b[^\"]*\")"
                + "(?=[^>]*\\shref=\"" + Pattern.quote(path) + "\")[^>]*>";
        assertTrue(Pattern.compile(anchor).matcher(html).find(),
                "Expected a project title link to " + path);
    }

    @Test
    void campusTitleLinksToItsProjectPage() throws Exception {
        String html = mvc.perform(get("/").param("koleksiyon", "kampus")
                        .with(user(viewer.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertGalleryTitleLink(html, "/projects/" + project.getProjectId());
    }

    @Test
    void exampleTitleLinksToItsExamplePage() throws Exception {
        String html = mvc.perform(get("/").param("koleksiyon", "ornek"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertGalleryTitleLink(html, "/examples/ornek-drone");
    }

    @Test
    void visitorCanOpenExampleAndReturnToExampleArchive() throws Exception {
        mvc.perform(get("/examples/ornek-drone"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Otonom Tarım İHA’sı")))
                .andExpect(content().string(containsString("koleksiyon=ornek#arsiv")));
    }

    @Test
    void unknownExampleReturnsNotFound() throws Exception {
        mvc.perform(get("/examples/does-not-exist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void loggedInUserSeesSummaryPurposeAndExperienceOfAPublicProject() throws Exception {
        mvc.perform(get("/projects/" + project.getProjectId()).with(user(viewer.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sensor network")))
                .andExpect(content().string(containsString("A campus sensor study")))
                .andExpect(content().string(containsString("Measure energy use")))
                .andExpect(content().string(containsString("Kalibrasyonu erken yapın.")));
    }

    @Test
    void approvalRequiredProjectShowsOnlyBasicInformation() throws Exception {
        setLevel(VisibilityLevel.APPROVAL_REQUIRED);
        mvc.perform(get("/projects/" + project.getProjectId()).with(user(viewer.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sensor network")))
                .andExpect(content().string(not(containsString("A campus sensor study"))))
                .andExpect(content().string(not(containsString("Kalibrasyonu erken yapın."))))
                .andExpect(content().string(containsString("onaylanınca açılır")))
                .andExpect(content().string(containsString("/projects/" + project.getProjectId() + "/access-request")));
    }

    @Test
    void teamOnlyProjectIsHiddenFromOthersButOpenForItsOwner() throws Exception {
        setLevel(VisibilityLevel.ADU_TEAM_ONLY);
        mvc.perform(get("/projects/" + project.getProjectId()).with(user(viewer.getEmail())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/projects/" + project.getProjectId()).with(user(owner.getEmail())))
                .andExpect(status().isOk());
    }

    @Test
    void unknownProjectIsNotFound() throws Exception {
        mvc.perform(get("/projects/does-not-exist").with(user(viewer.getEmail())))
                .andExpect(status().isNotFound());
    }
}
