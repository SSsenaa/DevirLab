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
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-03 (TASK-04): the full name can be changed; the academic title is optional and only for advisors. */
@SpringBootTest
@AutoConfigureMockMvc
class ProfileEditingTest {
    private static final String STUDENT = "ayse@stu.adu.edu.tr";
    private static final String ADVISOR = "mehmet@adu.edu.tr";

    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;

    @BeforeEach
    void setUp() {
        projects.deleteAll();
        users.deleteAll();
        account("Ayşe Yılmaz", STUDENT, UserRole.STUDENT, null);
        account("Mehmet Kaya", ADVISOR, UserRole.ACADEMIC_ADVISOR, "Dr.");
    }

    private void account(String name, String email, UserRole role, String title) {
        User account = new User(name, email, role);
        account.setAcademicTitle(title);
        account.setPasswordHash("unused-by-mock-session");
        account.setVerified(true);
        users.save(account);
    }

    private User saved(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    @Test
    void studentChangesNameAndStatusButNeverGetsATitle() throws Exception {
        mvc.perform(get("/profile").with(user(STUDENT))).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("value=\"Ayşe Yılmaz\""),
                        containsString("name=\"graduated\""), not(containsString("name=\"academicTitle\"")))));
        mvc.perform(post("/profile").with(user(STUDENT)).with(csrf()).param("fullName", "  Ayşe Demir ")
                        .param("graduated", "true").param("academicTitle", "Prof. Dr."))
                .andExpect(redirectedUrl("/profile"));
        assertThat(saved(STUDENT).getFullName()).isEqualTo("Ayşe Demir");
        assertThat(saved(STUDENT).isGraduated()).isTrue();
        assertThat(saved(STUDENT).getAcademicTitle()).isNull();
        assertThat(saved(ADVISOR).getFullName()).isEqualTo("Mehmet Kaya");
    }

    @Test
    void advisorChangesAndClearsTheOptionalTitle() throws Exception {
        mvc.perform(get("/profile").with(user(ADVISOR))).andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("value=\"Dr.\""),
                        not(containsString("name=\"graduated\"")), not(containsString("name=\"address\"")))));
        mvc.perform(post("/profile").with(user(ADVISOR)).with(csrf()).param("fullName", "Mehmet Kaya")
                        .param("academicTitle", "Doç. Dr.").param("graduated", "true"))
                .andExpect(redirectedUrl("/profile"));
        assertThat(saved(ADVISOR).getTitledName()).isEqualTo("Doç. Dr. Mehmet Kaya");
        assertThat(saved(ADVISOR).isGraduated()).isFalse();
        mvc.perform(post("/profile").with(user(ADVISOR)).with(csrf()).param("fullName", "Mehmet Kaya")
                        .param("academicTitle", " "))
                .andExpect(redirectedUrl("/profile"));
        assertThat(saved(ADVISOR).getAcademicTitle()).isNull();
    }

    @Test
    void invalidValuesAreShownAgainAndNotSaved() throws Exception {
        mvc.perform(post("/profile").with(user(ADVISOR)).with(csrf()).param("fullName", "   ")
                        .param("academicTitle", "x".repeat(61)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "fullName", "academicTitle"))
                .andExpect(content().string(containsString("Akademik unvan en fazla 60 karakter olabilir.")));
        mvc.perform(post("/profile").with(user(STUDENT)).with(csrf()).param("fullName", "x".repeat(101)))
                .andExpect(model().attributeHasFieldErrors("form", "fullName"));
        assertThat(saved(ADVISOR).getTitledName()).isEqualTo("Dr. Mehmet Kaya");
        assertThat(saved(STUDENT).getFullName()).isEqualTo("Ayşe Yılmaz");
    }

    @Test
    void advisorCannotChangeTheLoginEmail() throws Exception {
        mvc.perform(post("/profile/email").with(user(ADVISOR)).with(csrf())
                        .param("address", "mehmet@example.org").param("password", "irrelevant"))
                .andExpect(status().isForbidden());
    }

    @Test
    void visitorIsSentToLogin() throws Exception {
        mvc.perform(get("/profile")).andExpect(status().is3xxRedirection());
    }
}
