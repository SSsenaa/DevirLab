package com.devirlab.visibility;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest
@AutoConfigureMockMvc
class VisibilitySettingTests {
    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;

    private User owner;
    private String path;

    @BeforeEach
    void setUp() throws Exception {
        projects.deleteAll();
        users.deleteAll();
        owner = addUser("student@adu.edu.tr", UserRole.STUDENT);
        String unitId = units.findByUnitName("Mühendislik Fakültesi").orElseThrow().getUnitId();
        String categoryId = categories.findByCategoryName("Bitirme Projesi").orElseThrow().getCategoryId();
        mvc.perform(post("/my-projects").with(user(owner.getEmail())).with(csrf())
                        .param("title", "Sensor network").param("summary", "A campus sensor study")
                        .param("purpose", "Measure energy use").param("startDate", "2026-11-27")
                        .param("unitId", unitId).param("categoryId", categoryId))
                .andExpect(redirectedUrl("/my-projects"));
        path = "/my-projects/" + projects.findAll().get(0).getProjectId() + "/visibility";
    }

    private User addUser(String email, UserRole role) {
        User account = new User("Test user", email, role);
        account.setPasswordHash("unused-by-mock-session");
        return users.save(account);
    }

    private Project project() {
        return projects.findAll().get(0);
    }

    @Test
    void newProjectIsPublicByDefault() {
        assertThat(project().getVisibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);
    }

    @Test
    void ownerCanChangeTheLevelAndUpdatedDateIsSaved() throws Exception {
        Project before = project();
        TestClock.waitForNextTick();
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("visibilityLevel", "APPROVAL_REQUIRED"))
                .andExpect(redirectedUrl("/my-projects"));
        Project after = project();
        assertThat(after.getVisibilityLevel()).isEqualTo(VisibilityLevel.APPROVAL_REQUIRED);
        assertThat(after.getVisibilitySetting().getUpdatedDate())
                .isAfter(before.getVisibilitySetting().getUpdatedDate());
        assertThat(after.getUpdatedDate()).isAfter(before.getUpdatedDate());
    }

    @Test
    void sameLevelDoesNotChangeUpdatedDate() throws Exception {
        Project before = project();
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("visibilityLevel", "PUBLIC"))
                .andExpect(redirectedUrl("/my-projects"));
        assertThat(project().getVisibilitySetting().getUpdatedDate())
                .isEqualTo(before.getVisibilitySetting().getUpdatedDate());
    }

    @Test
    void ownerCanOpenTheFormWithTheCurrentLevelSelected() throws Exception {
        mvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(view().name("visibility/form"))
                .andExpect(model().attribute("form", new VisibilityForm(VisibilityLevel.PUBLIC)))
                .andExpect(content().string(containsString("Proje ayrıntılarını kimler görebilir?")))
                .andExpect(content().string(containsString("class=\"choice\"")));
    }

    @Test
    void unknownOrMissingLevelIsAFormError() throws Exception {
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("visibilityLevel", "SECRET"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "visibilityLevel"));
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "visibilityLevel"));
        assertThat(project().getVisibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);
    }

    @Test
    void onlyTheOwnerCanChangeTheLevel() throws Exception {
        User other = addUser("other@adu.edu.tr", UserRole.STUDENT);
        mvc.perform(get(path).with(user(other.getEmail()))).andExpect(status().isNotFound());
        mvc.perform(post(path).with(user(other.getEmail())).with(csrf())
                .param("visibilityLevel", "ADU_TEAM_ONLY")).andExpect(status().isNotFound());
        // Since TASK-03, visitors are sent to the login page before they reach the project pages.
        mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        assertThat(project().getVisibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);
    }
}