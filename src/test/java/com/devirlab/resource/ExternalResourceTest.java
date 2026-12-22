package com.devirlab.resource;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.ExternalResource;
import com.devirlab.domain.Project;
import com.devirlab.domain.ResourceType;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-13 acceptance criteria: the owner adds resources; title, URL and type are required (TASK-15). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExternalResourceTest {

    private static final String REPO = "https://github.com/example/sensor";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private ProjectRepository projects;
    @Autowired
    private AcademicUnitRepository units;
    @Autowired
    private CategoryRepository categories;
    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User student;
    private Project project;
    private String path;

    @BeforeEach
    void setUp() {
        owner = newUser("resource.owner@stu.adu.edu.tr", UserRole.STUDENT);
        student = newUser("resource.student@stu.adu.edu.tr", UserRole.STUDENT);
        project = newProject(VisibilityLevel.PUBLIC);
        path = "/my-projects/" + project.getProjectId() + "/resources";
    }

    @ParameterizedTest
    @EnumSource(ResourceType.class)
    void ownerAddsAResourceOfEveryType(ResourceType type) throws Exception {
        LocalDateTime before = project.getUpdatedDate();

        add(owner, "  Kaynak kod  ", " " + REPO + " ", type.name()).andExpect(redirectedUrl(path));

        assertThat(storedResources()).singleElement().satisfies(resource -> {
            assertThat(resource.getResourceId()).isNotBlank();
            assertThat(resource.getTitle()).isEqualTo("Kaynak kod");
            assertThat(resource.getUrl()).isEqualTo(REPO);
            assertThat(resource.getResourceType()).isEqualTo(type);
        });
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getUpdatedDate()).isAfter(before);
    }

    @Test
    void projectCanHaveSeveralResourcesAndTheyAreListed() throws Exception {
        add(owner, "Kaynak kod", REPO, "GITHUB_REPOSITORY");
        add(owner, "Canlı demo", "https://demo.example.com", "DEMO");

        assertThat(storedResources()).hasSize(2);
        mockMvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("viewer")) // the top menu shows the logged-in user
                .andExpect(content().string(containsString("Kaynak kod")))
                .andExpect(content().string(containsString("href=\"https://demo.example.com\"")));
    }

    @Test
    void titleUrlAndTypeAreRequired() throws Exception {
        add(owner, " ", "", "")
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "title", "url", "resourceType"))
                .andExpect(content().string(containsString("Kaynak türü zorunludur.")));

        assertThat(storedResources()).isEmpty();
    }

    @Test
    void unknownTypeIsRefused() throws Exception {
        add(owner, "Video", "https://example.com/video", "VIDEO")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Listeden bir kaynak türü seç.")));

        assertThat(storedResources()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "data:text/html,x", "ftp://example.com/a", "github.com/example",
            "https://", "https://exa mple.com", "https://user:secret@example.com"})
    void onlyWebAddressesAreAccepted(String url) throws Exception {
        add(owner, "Kaynak", url, "OTHER")
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "url"));

        assertThat(storedResources()).isEmpty();
    }

    @Test
    void tooLongValuesAreRefused() throws Exception {
        add(owner, "a".repeat(256), "https://example.com/" + "a".repeat(2000), "OTHER")
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "title", "url"));

        assertThat(storedResources()).isEmpty();
    }

    @Test
    void sameAddressIsNotAddedTwice() throws Exception {
        add(owner, "Kaynak kod", REPO, "GITHUB_REPOSITORY");
        add(owner, "Depo", REPO, "OTHER")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bu bağlantı projeye zaten eklenmiş.")));

        assertThat(storedResources()).hasSize(1);
    }

    @Test
    void onlyTheOwnerCanOpenThePageAndAdd() throws Exception {
        mockMvc.perform(get(path).with(user(student.getEmail()))).andExpect(status().isNotFound());
        add(student, "Kaynak", REPO, "OTHER").andExpect(status().isNotFound());
        User advisor = newUser("resource.advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        add(advisor, "Kaynak", REPO, "OTHER").andExpect(status().isForbidden());
        mockMvc.perform(post(path).with(csrf())).andExpect(redirectedUrlPattern("**/login"));

        assertThat(storedResources()).isEmpty();
    }

    @Test
    void readersWithFullAccessSeeTheLinkInTheDetails() throws Exception {
        add(owner, "Kaynak kod", REPO, "GITHUB_REPOSITORY");

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(student.getEmail())))
                .andExpect(content().string(containsString("href=\"" + REPO + "\"")))
                .andExpect(content().string(containsString("GitHub deposu")));
        // visitors only get the basic information of a public project
        mockMvc.perform(get("/").param("koleksiyon", "kampus"))
                .andExpect(content().string(containsString(project.getTitle())))
                .andExpect(content().string(not(containsString(REPO))));
    }

    @Test
    void lockedProjectDoesNotRevealItsResources() throws Exception {
        project = newProject(VisibilityLevel.APPROVAL_REQUIRED);
        path = "/my-projects/" + project.getProjectId() + "/resources";
        add(owner, "Kaynak kod", REPO, "GITHUB_REPOSITORY");

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(student.getEmail())))
                .andExpect(content().string(containsString(project.getTitle())))
                .andExpect(content().string(not(containsString(REPO))));
    }

    @Test
    void resourcesAreDeletedWithTheirProject() throws Exception {
        add(owner, "Kaynak kod", REPO, "GITHUB_REPOSITORY");

        projects.deleteById(project.getProjectId());

        assertThat(storedResources()).isEmpty();
    }

    private ResultActions add(User who, String title, String url, String type) throws Exception {
        return mockMvc.perform(post(path).with(csrf()).with(user(who.getEmail()))
                .param("title", title).param("url", url).param("resourceType", type));
    }

    /** Reads from the database, not from the persistence context. */
    private List<ExternalResource> storedResources() {
        entityManager.flush();
        entityManager.clear();
        return entityManager.createQuery("select r from ExternalResource r where r.project.projectId = :id",
                ExternalResource.class).setParameter("id", project.getProjectId()).getResultList();
    }

    private User newUser(String email, UserRole role) {
        User user = new User("Resource Tester", email, role);
        user.setPasswordHash("not-used-in-these-tests");
        user.setVerified(true);
        return users.save(user);
    }

    private Project newProject(VisibilityLevel level) {
        Project created = new Project();
        created.setTitle("Resource Project " + level);
        created.setSummary("Summary");
        created.setPurpose("Purpose");
        created.setStartDate(LocalDate.of(2025, 2, 10));
        created.setOwner(owner);
        created.setAcademicUnit(units.save(new AcademicUnit("Resource Unit " + System.nanoTime())));
        created.setCategory(categories.save(new Category("Resource Category " + System.nanoTime())));
        created.setVisibilitySetting(new VisibilitySetting(level));
        return projects.saveAndFlush(created);
    }
}
