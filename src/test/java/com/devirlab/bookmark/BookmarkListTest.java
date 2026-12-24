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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-28 (TASK-34): bookmarked projects are listed on the "Kaydettiklerim" page. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookmarkListTest {

    private static final String PAGE = "/bookmarks";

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

    private User owner;
    private User student;
    private User otherStudent;
    private Project first;
    private Project second;

    @BeforeEach
    void setUp() {
        owner = newUser("list.owner@stu.adu.edu.tr");
        student = newUser("list.student@stu.adu.edu.tr");
        otherStudent = newUser("list.other@stu.adu.edu.tr");
        first = newProject("Kaydedilen Birinci Proje", VisibilityLevel.PUBLIC);
        second = newProject("Kaydedilen İkinci Proje", VisibilityLevel.APPROVAL_REQUIRED);
    }

    @Test
    void bookmarkedProjectsAreListed() throws Exception {
        bookmarks.save(new Bookmark(student, first));
        bookmarks.save(new Bookmark(student, second));

        mockMvc.perform(get(PAGE).with(user(student.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kaydedilen Birinci Proje")))
                .andExpect(content().string(containsString("Kaydedilen İkinci Proje")))
                .andExpect(content().string(containsString("/projects/" + first.getProjectId())));
    }

    @Test
    void onlyTheUsersOwnBookmarksAreListed() throws Exception {
        bookmarks.save(new Bookmark(otherStudent, first));

        mockMvc.perform(get(PAGE).with(user(student.getEmail())))
                .andExpect(content().string(containsString("Henüz kaydettiğin bir proje yok.")))
                .andExpect(content().string(not(containsString("Kaydedilen Birinci Proje"))));
        assertThat(bookmarkService.savedBookmarks(otherStudent)).hasSize(1);
    }

    @Test
    void projectThatIsNoLongerVisibleIsLeftOut() throws Exception {
        bookmarks.save(new Bookmark(student, first));
        // the owner limits the project to the project team after it was saved
        first.getVisibilitySetting().setVisibilityLevel(VisibilityLevel.ADU_TEAM_ONLY);
        projects.save(first);

        mockMvc.perform(get(PAGE).with(user(student.getEmail())))
                .andExpect(content().string(not(containsString("Kaydedilen Birinci Proje"))));
    }

    @Test
    void visitorsAreSentToTheLoginPage() throws Exception {
        mockMvc.perform(get(PAGE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void pageShowsTheSignedInMenuWithTheBookmarksLink() throws Exception {
        mockMvc.perform(get(PAGE).with(user(student.getEmail())))
                .andExpect(content().string(containsString("account-menu")))
                .andExpect(content().string(not(containsString("login-link"))))
                .andExpect(content().string(containsString("href=\"/my-projects\"")))
                .andExpect(content().string(containsString("href=\"" + PAGE + "\"")))
                .andExpect(content().string(containsString("data-page=\"bookmarks\"")));
    }

    private User newUser(String email) {
        User user = new User("Bookmark List Tester", email, UserRole.STUDENT);
        user.setPasswordHash("not-used-in-these-tests");
        user.setVerified(true);
        return users.save(user);
    }

    private Project newProject(String title, VisibilityLevel level) {
        Project created = new Project();
        created.setTitle(title);
        created.setSummary("Summary");
        created.setPurpose("Purpose");
        created.setStartDate(LocalDate.of(2025, 2, 10));
        created.setOwner(owner);
        created.setAcademicUnit(units.save(new AcademicUnit("Bookmark List Unit " + System.nanoTime())));
        created.setCategory(categories.save(new Category("Bookmark List Category " + System.nanoTime())));
        created.setVisibilitySetting(new VisibilitySetting(level));
        return projects.save(created);
    }
}
