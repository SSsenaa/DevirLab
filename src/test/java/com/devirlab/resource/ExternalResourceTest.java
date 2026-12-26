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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-13 acceptance criteria: the owner adds resources; title, URL and type are required (TASK-15).
 * US-14 acceptance criteria: only the owner edits or removes; a removed resource no longer appears (TASK-16).
 */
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
        LocalDateTime before = backdatedProject();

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

    @Test
    void ownerEditsAResource() throws Exception {
        String id = addedResource("Kaynak kod", REPO);
        LocalDateTime before = backdatedProject();

        mockMvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(content().string(containsString("/resources/" + id + "/edit")))
                .andExpect(content().string(containsString("/resources/" + id + "/remove")));
        mockMvc.perform(get(path + "/" + id + "/edit").with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kaynağı düzenle")))
                .andExpect(content().string(containsString("value=\"Kaynak kod\"")))
                .andExpect(content().string(containsString("value=\"" + REPO + "\"")));
        edit(owner, id, " Canlı demo ", "https://demo.example.com", "DEMO").andExpect(redirectedUrl(path));

        assertThat(storedResources()).singleElement().satisfies(resource -> {
            assertThat(resource.getResourceId()).isEqualTo(id);
            assertThat(resource.getTitle()).isEqualTo("Canlı demo");
            assertThat(resource.getUrl()).isEqualTo("https://demo.example.com");
            assertThat(resource.getResourceType()).isEqualTo(ResourceType.DEMO);
        });
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getUpdatedDate()).isAfter(before);
    }

    @Test
    void resourceKeepsItsOwnAddressButCannotTakeAnotherOne() throws Exception {
        String id = addedResource("Kaynak kod", REPO);
        add(owner, "Demo", "https://demo.example.com", "DEMO");

        edit(owner, id, "Depo", REPO, "GITHUB_REPOSITORY").andExpect(redirectedUrl(path));
        edit(owner, id, "Depo", "https://demo.example.com", "GITHUB_REPOSITORY")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bu bağlantı projeye zaten eklenmiş.")));

        assertThat(storedResources()).filteredOn(resource -> resource.getResourceId().equals(id))
                .singleElement().satisfies(resource -> {
                    assertThat(resource.getTitle()).isEqualTo("Depo");
                    assertThat(resource.getUrl()).isEqualTo(REPO);
                });
    }

    @Test
    void invalidEditIsRefusedAndNothingChanges() throws Exception {
        String id = addedResource("Kaynak kod", REPO);

        edit(owner, id, " ", "javascript:alert(1)", "")
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "title", "url", "resourceType"))
                .andExpect(content().string(containsString("/resources/" + id + "/edit")));

        assertUnchanged(id);
    }

    @Test
    void savingWithoutAChangeDoesNotRefreshTheProject() throws Exception {
        String id = addedResource("Kaynak kod", REPO);
        LocalDateTime before = backdatedProject();

        edit(owner, id, "Kaynak kod", REPO, "GITHUB_REPOSITORY")
                .andExpect(redirectedUrl(path))
                .andExpect(flash().attribute("notice", "Bir değişiklik yapmadın."));

        assertUnchanged(id);
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getUpdatedDate()).isEqualTo(before);
    }

    @Test
    void removedResourceNoLongerAppearsOnTheProject() throws Exception {
        String id = addedResource("Kaynak kod", REPO);
        add(owner, "Demo", "https://demo.example.com", "DEMO");
        LocalDateTime before = backdatedProject();

        remove(owner, id).andExpect(redirectedUrl(path));

        assertThat(storedResources()).singleElement()
                .satisfies(resource -> assertThat(resource.getTitle()).isEqualTo("Demo"));
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getUpdatedDate()).isAfter(before);
        mockMvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(content().string(not(containsString(REPO))));
        mockMvc.perform(get("/projects/" + project.getProjectId()).with(user(student.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("https://demo.example.com")))
                .andExpect(content().string(not(containsString(REPO))));
        remove(owner, id).andExpect(status().isNotFound());
    }

    @Test
    void onlyTheOwnerCanEditOrRemove() throws Exception {
        String id = addedResource("Kaynak kod", REPO);
        User advisor = newUser("resource.advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);

        mockMvc.perform(get(path + "/" + id + "/edit").with(user(student.getEmail()))).andExpect(status().isNotFound());
        edit(student, id, "Başka", "https://example.com", "OTHER").andExpect(status().isNotFound());
        remove(student, id).andExpect(status().isNotFound());
        edit(advisor, id, "Başka", "https://example.com", "OTHER").andExpect(status().isForbidden());
        remove(advisor, id).andExpect(status().isForbidden());
        mockMvc.perform(post(path + "/" + id + "/remove").with(csrf())).andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(post(path + "/" + id + "/remove").with(user(owner.getEmail()))) // no CSRF token
                .andExpect(status().isForbidden());

        assertUnchanged(id);
    }

    @Test
    void resourceIsNotReachableThroughAnotherProject() throws Exception {
        String id = addedResource("Kaynak kod", REPO);
        String ownPath = path;
        owner = student;
        path = "/my-projects/" + newProject(VisibilityLevel.PUBLIC).getProjectId() + "/resources";

        edit(student, id, "Başka", "https://example.com", "OTHER").andExpect(status().isNotFound());
        remove(student, id).andExpect(status().isNotFound());

        path = ownPath;
        assertUnchanged(id);
    }

    private String addedResource(String title, String url) throws Exception {
        add(owner, title, url, "GITHUB_REPOSITORY").andExpect(redirectedUrl(path));
        return storedResources().get(0).getResourceId();
    }

    private void assertUnchanged(String id) {
        assertThat(storedResources()).singleElement().satisfies(resource -> {
            assertThat(resource.getResourceId()).isEqualTo(id);
            assertThat(resource.getTitle()).isEqualTo("Kaynak kod");
            assertThat(resource.getUrl()).isEqualTo(REPO);
            assertThat(resource.getResourceType()).isEqualTo(ResourceType.GITHUB_REPOSITORY);
        });
    }

    private ResultActions edit(User who, String id, String title, String url, String type) throws Exception {
        return mockMvc.perform(post(path + "/" + id + "/edit").with(csrf()).with(user(who.getEmail()))
                .param("title", title).param("url", url).param("resourceType", type));
    }

    private ResultActions remove(User who, String id) throws Exception {
        return mockMvc.perform(post(path + "/" + id + "/remove").with(csrf()).with(user(who.getEmail())));
    }

    private ResultActions add(User who, String title, String url, String type) throws Exception {
        return mockMvc.perform(post(path).with(csrf()).with(user(who.getEmail()))
                .param("title", title).param("url", url).param("resourceType", type));
    }

    /** Sets the stored updatedDate to a past day, so a refresh is visible even within one clock tick. */
    private LocalDateTime backdatedProject() {
        LocalDateTime past = LocalDateTime.of(2026, 1, 1, 12, 0);
        entityManager.flush();
        entityManager.createQuery("update Project p set p.updatedDate = :past where p.projectId = :id")
                .setParameter("past", past).setParameter("id", project.getProjectId()).executeUpdate();
        entityManager.clear();
        return past;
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
