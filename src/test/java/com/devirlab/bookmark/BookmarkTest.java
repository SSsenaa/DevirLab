package com.devirlab.bookmark;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Bookmark;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.BookmarkRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-27 acceptance criteria: saving a project (TASK-32) at most once per user (TASK-33). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookmarkTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BookmarkRepository bookmarks;
    @Autowired
    private UserRepository users;
    @Autowired
    private ProjectRepository projects;
    @Autowired
    private AcademicUnitRepository units;
    @Autowired
    private CategoryRepository categories;

    private User owner;
    private User student;
    private User otherStudent;
    private User advisor;
    private Project project;

    @BeforeEach
    void setUp() {
        owner = newUser("bookmark.owner@stu.adu.edu.tr", UserRole.STUDENT);
        student = newUser("bookmark.student@stu.adu.edu.tr", UserRole.STUDENT);
        otherStudent = newUser("bookmark.other@stu.adu.edu.tr", UserRole.STUDENT);
        advisor = newUser("bookmark.advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        project = newProject(VisibilityLevel.PUBLIC);
    }

    @Test
    void savingStoresUserProjectAndDate() throws Exception {
        save(student, project)
                .andExpect(redirectedUrl("/?koleksiyon=kampus&proje=" + project.getProjectId()))
                .andExpect(flash().attribute("bookmarkNotice", "Proje kaydedildi."));

        List<Bookmark> saved = bookmarksOf(project);
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getUser()).isEqualTo(student);
        assertThat(saved.get(0).getSavedDate()).isNotNull();
    }

    @Test
    void sameProjectIsNotSavedTwiceByTheSameUser() throws Exception {
        save(student, project);
        save(student, project)
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("bookmarkNotice", "Bu proje zaten kayıtlı."));

        assertThat(bookmarksOf(project)).hasSize(1);
    }

    @Test
    void databaseRefusesADuplicateBookmark() {
        bookmarks.saveAndFlush(new Bookmark(student, project));

        assertThatThrownBy(() -> bookmarks.saveAndFlush(new Bookmark(student, project)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void differentUsersCanSaveTheSameProject() throws Exception {
        save(student, project);
        save(otherStudent, project);

        assertThat(bookmarksOf(project)).hasSize(2);
    }

    @Test
    void detailsShowKaydetAndThenKaydedildi() throws Exception {
        String action = "/projects/" + project.getProjectId() + "/bookmark";

        gallery(student).andExpect(content().string(containsString(action)));
        save(student, project);
        gallery(student)
                .andExpect(content().string(not(containsString(action))))
                .andExpect(content().string(containsString("Kaydedildi")));
        gallery(otherStudent).andExpect(content().string(containsString(action)));
    }

    @Test
    void noticeIsShownInTheDetailsOfTheSavedProject() throws Exception {
        mockMvc.perform(get("/").param("koleksiyon", "kampus").param("proje", project.getProjectId())
                        .flashAttr("bookmarkNotice", "Proje kaydedildi.").with(user(student.getEmail())))
                .andExpect(content().string(containsString("Proje kaydedildi.")));
        mockMvc.perform(get("/").param("koleksiyon", "kampus").param("proje", "another-project")
                        .flashAttr("bookmarkNotice", "Proje kaydedildi.").with(user(student.getEmail())))
                .andExpect(content().string(not(containsString("Proje kaydedildi."))));
    }

    @Test
    void projectWithBasicInformationCanBeSaved() throws Exception {
        Project restricted = newProject(VisibilityLevel.APPROVAL_REQUIRED);

        save(student, restricted).andExpect(status().is3xxRedirection());

        assertThat(bookmarksOf(restricted)).hasSize(1);
    }

    @Test
    void hiddenAndUnknownProjectsAreNotFound() throws Exception {
        Project hidden = newProject(VisibilityLevel.ADU_TEAM_ONLY);

        save(student, hidden).andExpect(status().isNotFound());
        mockMvc.perform(post("/projects/no-such-project/bookmark").with(csrf()).with(user(student.getEmail())))
                .andExpect(status().isNotFound());

        assertThat(bookmarksOf(hidden)).isEmpty();
    }

    @Test
    void onlyStudentsCanSave() throws Exception {
        gallery(advisor).andExpect(content().string(not(containsString("/bookmark\""))));
        save(advisor, project).andExpect(status().isForbidden());

        assertThat(bookmarksOf(project)).isEmpty();
    }

    @Test
    void visitorsGetNoButtonAndAreSentToLogin() throws Exception {
        mockMvc.perform(get("/").param("koleksiyon", "kampus"))
                .andExpect(content().string(not(containsString("/bookmark\""))));
        mockMvc.perform(post("/projects/" + project.getProjectId() + "/bookmark").with(csrf()))
                .andExpect(redirectedUrlPattern("**/login"));
    }

    private ResultActions save(User who, Project what) throws Exception {
        return mockMvc.perform(post("/projects/" + what.getProjectId() + "/bookmark")
                .with(csrf()).with(user(who.getEmail())));
    }

    private ResultActions gallery(User who) throws Exception {
        return mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(who.getEmail())))
                .andExpect(status().isOk());
    }

    private List<Bookmark> bookmarksOf(Project what) {
        return bookmarks.findAll().stream()
                .filter(b -> b.getProject().getProjectId().equals(what.getProjectId()))
                .toList();
    }

    private User newUser(String email, UserRole role) {
        User user = new User("Bookmark Tester", email, role);
        user.setPasswordHash("not-used-in-these-tests");
        user.setVerified(true);
        return users.save(user);
    }

    private Project newProject(VisibilityLevel level) {
        Project created = new Project();
        created.setTitle("Bookmark Project " + level);
        created.setSummary("Summary");
        created.setPurpose("Purpose");
        created.setStartDate(LocalDate.of(2025, 2, 10));
        created.setOwner(owner);
        created.setAcademicUnit(units.save(new AcademicUnit("Bookmark Unit " + System.nanoTime())));
        created.setCategory(categories.save(new Category("Bookmark Category " + System.nanoTime())));
        created.setVisibilitySetting(new VisibilitySetting(level));
        return projects.save(created);
    }
}
