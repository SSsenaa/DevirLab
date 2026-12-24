package com.devirlab.web;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The side menu leads to the user's own pages, and no page has two links for the same job. */
@SpringBootTest
@AutoConfigureMockMvc
class SidebarMenuTest {
    private static final String VIEWED = "href=\"/?incelenen=1#arsiv\"";

    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;

    @BeforeEach
    void setUp() {
        projects.deleteAll();
        users.deleteAll();
    }

    private String home(String email, UserRole role) throws Exception {
        User account = new User("Test user", email, role);
        account.setPasswordHash("unused-by-mock-session");
        users.save(account);
        return mvc.perform(get("/").with(user(email))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void studentSeesEachPersonalPageExactlyOnce() throws Exception {
        String page = home("student@adu.edu.tr", UserRole.STUDENT);
        for (String link : new String[] {"href=\"/profile\"", "href=\"/my-projects\"", "href=\"/teams\"", VIEWED,
                "data-open=\"about\"", "data-open=\"contact\""}) {
            assertThat(page).containsOnlyOnce(link);
        }
        assertProfileIsOnlyInTheAccountMenu(page);
    }

    /** "Profili düzenle" is in the account menu, above "Oturumu kapat", and not repeated in the side menu. */
    private void assertProfileIsOnlyInTheAccountMenu(String page) {
        assertThat(page).containsOnlyOnce("href=\"/profile\"");
        assertThat(page.substring(page.indexOf("class=\"account-options\"")))
                .containsSubsequence("href=\"/profile\"", "Profili düzenle", "Oturumu kapat", "id=\"sidebar\"");
    }

    @Test
    void filtersAreNotRepeatedInTheMenu() throws Exception {
        assertThat(home("student@adu.edu.tr", UserRole.STUDENT))
                .doesNotContain("odak=", "Yıllara göre", "Yarışma ve destekler")
                .contains("id=\"years\"", "id=\"category\"", "id=\"program\"", "id=\"unit\"");
    }

    @Test
    void advisorDoesNotSeeStudentPages() throws Exception {
        String page = home("advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        assertProfileIsOnlyInTheAccountMenu(page);
        assertThat(page)
                .contains(VIEWED)
                .doesNotContain("href=\"/my-projects\"", "href=\"/teams\"");
    }

    @Test
    void visitorHasNoViewedList() throws Exception {
        assertThat(mvc.perform(get("/").param("koleksiyon", "ornek")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString())
                .doesNotContain(VIEWED, "data-viewer");
    }
}
