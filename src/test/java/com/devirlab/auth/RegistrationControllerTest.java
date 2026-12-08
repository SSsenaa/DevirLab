package com.devirlab.auth;

import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegistrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void registrationPageIsOpen() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"));
    }

    @Test
    void validRegistrationRedirectsToSuccessPage() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "Zeynep Ak")
                        .param("email", "zeynep.ak@stu.adu.edu.tr")
                        .param("role", "STUDENT")
                        .param("password", "Password123")
                        .param("confirmPassword", "Password123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/register/success"))
                .andExpect(flash().attribute("registeredEmail", "zeynep.ak@stu.adu.edu.tr"));

        assertThat(userRepository.existsByEmailIgnoreCase("zeynep.ak@stu.adu.edu.tr")).isTrue();
    }

    @Test
    void missingFieldsShowErrors() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "")
                        .param("email", "")
                        .param("password", "short")
                        .param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeHasFieldErrors("form", "fullName", "email", "password", "role"));
    }

    @Test
    void nonUniversityEmailShowsError() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "Outside User")
                        .param("email", "outside@gmail.com")
                        .param("role", "STUDENT")
                        .param("password", "Password123")
                        .param("confirmPassword", "Password123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "email"));

        assertThat(userRepository.existsByEmailIgnoreCase("outside@gmail.com")).isFalse();
    }
}
