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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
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

/** US-28 (TASK-35): a bookmark can be removed from the "Kaydettiklerim" page. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookmarkRemoveTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BookmarkService bookmarkService;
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

    private User student;
    private User otherStudent;
    private Project project;
    private Bookmark bookmark;

    @BeforeEach
    void setUp() {
        User owner = newUser("remove.owner@stu.adu.edu.tr");
        student = newUser("remove.student@stu.adu.edu.tr");
        otherStudent = newUser("remove.other@stu.adu.edu.tr");
        project = newProject(owner);
        bookmark = bookmarks.save(new Bookmark(student, project));
    }

    private ResultActions remove(User who, String bookmarkId) throws Exception {
        return mockMvc.perform(post("/bookmarks/" + bookmarkId + "/remove").with(csrf()).with(user(who.getEmail())));
    }

    @Test
    void listOffersARemoveButton() throws Exception {
        mockMvc.perform(get("/bookmarks").with(user(student.getEmail())))
                .andExpect(content().string(containsString("/bookmarks/" + bookmark.getBookmarkId() + "/remove")))
                .andExpect(content().string(containsString("</i> Projeyi kaldır</button>")));
    }

    @Test
    void ownBookmarkIsRemoved() throws Exception {
        remove(student, bookmark.getBookmarkId())
                .andExpect(redirectedUrl("/bookmarks"))
                .andExpect(flash().attribute("notice", "\"Kaldırılacak Proje\" kaydettiklerinden kaldırıldı."));

        assertThat(bookmarks.findById(bookmark.getBookmarkId())).isEmpty();
        mockMvc.perform(get("/bookmarks").with(user(student.getEmail())))
                .andExpect(content().string(not(containsString("Kaldırılacak Proje"))))
                .andExpect(content().string(containsString("Henüz kaydettiğin bir proje yok.")));
    }

    @Test
    void removedProjectCanBeSavedAgain() throws Exception {
        remove(student, bookmark.getBookmarkId());

        assertThat(bookmarkService.savedProjectIds(student)).doesNotContain(project.getProjectId());
        assertThat(bookmarkService.save(student, project.getProjectId())).isTrue();
    }

    @Test
    void someoneElsesBookmarkCannotBeRemoved() throws Exception {
        remove(otherStudent, bookmark.getBookmarkId())
                .andExpect(status().isNotFound());

        assertThat(bookmarks.findById(bookmark.getBookmarkId())).isPresent();
    }

    @Test
    void unknownBookmarkIsNotFound() throws Exception {
        remove(student, "no-such-bookmark")
                .andExpect(status().isNotFound());
    }

    @Test
    void visitorsAreSentToTheLoginPage() throws Exception {
        mockMvc.perform(post("/bookmarks/" + bookmark.getBookmarkId() + "/remove").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        assertThat(bookmarks.findById(bookmark.getBookmarkId())).isPresent();
    }

    private User newUser(String email) {
        User user = new User("Bookmark Remove Tester", email, UserRole.STUDENT);
        user.setPasswordHash("not-used-in-these-tests");
        user.setVerified(true);
        return users.save(user);
    }

    private Project newProject(User owner) {
        Project created = new Project();
        created.setTitle("Kaldırılacak Proje");
        created.setSummary("Summary");
        created.setPurpose("Purpose");
        created.setStartDate(LocalDate.of(2025, 2, 10));
        created.setOwner(owner);
        created.setAcademicUnit(units.save(new AcademicUnit("Bookmark Remove Unit " + System.nanoTime())));
        created.setCategory(categories.save(new Category("Bookmark Remove Category " + System.nanoTime())));
        created.setVisibilitySetting(new VisibilitySetting(VisibilityLevel.PUBLIC));
        return projects.save(created);
    }
}
