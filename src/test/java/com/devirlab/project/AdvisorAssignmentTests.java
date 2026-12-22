package com.devirlab.project;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AccessRequestRepository;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-12 (TASK-14): the owner selects an academic advisor, who then reads the project without a request. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdvisorAssignmentTests {
    private static final String PURPOSE = "Measure energy use";

    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;
    @Autowired AccessRequestRepository accessRequests;

    private User owner;
    private User advisor;
    private User otherAdvisor;

    @BeforeEach
    void setUp() {
        accessRequests.deleteAll();
        projects.deleteAll();
        users.deleteAll();
        users.flush();
        owner = addUser("Ada Owner", "owner@stu.adu.edu.tr", UserRole.STUDENT, true);
        advisor = addUser("Mehmet Kaya", "mkaya@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true);
        advisor.setAcademicTitle("Doç. Dr.");
        otherAdvisor = addUser("Zeynep Demir", "zdemir@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true);
    }

    private User addUser(String name, String email, UserRole role, boolean verified) {
        User account = new User(name, email, role);
        account.setPasswordHash("unused-by-mock-session");
        account.setVerified(verified);
        return users.save(account);
    }

    private ResultActions submit(String path, String advisorId) throws Exception {
        return mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                .param("title", "Sensor network").param("summary", "A campus sensor study")
                .param("purpose", PURPOSE).param("startDate", "2026-11-27")
                .param("unitId", units.findByUnitName("Mühendislik Fakültesi").orElseThrow().getUnitId())
                .param("categoryId", categories.findByCategoryName("Bitirme Projesi").orElseThrow().getCategoryId())
                .param("advisorId", advisorId));
    }

    private Project createProject(User selected) throws Exception {
        submit("/my-projects", selected == null ? "" : selected.getUserId()).andExpect(redirectedUrl("/my-projects"));
        return projects.findAll().get(0);
    }

    private String page(String path, User viewer) throws Exception {
        return HtmlUtils.htmlUnescape(mvc.perform(get(path).with(user(viewer.getEmail())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void formListsOnlyVerifiedAdvisors() throws Exception {
        addUser("Unverified Advisor", "unverified@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, false);
        addUser("Plain Student", "plain@stu.adu.edu.tr", UserRole.STUDENT, true);

        assertThat(page("/my-projects/new", owner))
                .contains("Danışman yok", "Doç. Dr. Mehmet Kaya (mkaya@adu.edu.tr)", "Zeynep Demir (zdemir@adu.edu.tr)")
                .doesNotContain("Unverified Advisor", "Plain Student");
    }

    @Test
    void ownerAssignsChangesAndRemovesTheAdvisor() throws Exception {
        Project project = createProject(advisor);
        String path = "/my-projects/" + project.getProjectId();
        assertThat(project.getAdvisor()).isEqualTo(advisor);
        assertThat(page(path + "/edit", owner)).containsPattern(
                "value=\"" + advisor.getUserId() + "\"\\s+selected=\"selected\"");

        submit(path, advisor.getUserId()).andExpect(flash().attribute("notice", "Herhangi bir değişiklik yapılmadı."));
        submit(path, otherAdvisor.getUserId()).andExpect(flash().attribute("notice", "Değişiklikler kaydedildi."));
        assertThat(project.getAdvisor()).isEqualTo(otherAdvisor);
        submit(path, "").andExpect(flash().attribute("notice", "Değişiklikler kaydedildi."));
        assertThat(project.getAdvisor()).isNull();
    }

    @Test
    void theAdvisorIsOptional() throws Exception {
        assertThat(createProject(null).getAdvisor()).isNull();
    }

    @Test
    void studentsUnverifiedAdvisorsAndUnknownIdsAreRejected() throws Exception {
        User student = addUser("Plain Student", "plain@stu.adu.edu.tr", UserRole.STUDENT, true);
        User unverified = addUser("Unverified Advisor", "unverified@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, false);
        for (String id : new String[] {student.getUserId(), owner.getUserId(), unverified.getUserId(), "missing"}) {
            submit("/my-projects", id).andExpect(status().isOk())
                    .andExpect(model().attributeHasFieldErrors("form", "advisorId"));
        }
        assertThat(projects.count()).isZero();
    }

    @Test
    void onlyTheAssignedAdvisorReadsRestrictedProjects() throws Exception {
        Project project = createProject(advisor);
        for (VisibilityLevel level : new VisibilityLevel[] {VisibilityLevel.ADU_TEAM_ONLY, VisibilityLevel.APPROVAL_REQUIRED}) {
            project.getVisibilitySetting().setVisibilityLevel(level);
            assertThat(page("/?koleksiyon=kampus", advisor)).contains("Sensor network", PURPOSE, "Doç. Dr. Mehmet Kaya");
            assertThat(page("/?koleksiyon=kampus", otherAdvisor)).doesNotContain(PURPOSE, "Doç. Dr. Mehmet Kaya");
        }
        // removing the advisor closes the project again
        submit("/my-projects/" + project.getProjectId(), "").andExpect(redirectedUrl("/my-projects"));
        assertThat(page("/?koleksiyon=kampus", advisor)).contains("Sensor network").doesNotContain(PURPOSE);
    }

    @Test
    void theAdvisorCannotEditTheProject() throws Exception {
        Project project = createProject(advisor);
        mvc.perform(get("/my-projects/" + project.getProjectId() + "/edit").with(user(advisor.getEmail())))
                .andExpect(status().isNotFound());
    }
}
