package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-02 acceptance criteria (TASK-03) and the login rules agreed with the project pages. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginLogoutTest {

    private static final String EMAIL = "login.test@stu.adu.edu.tr";
    private static final String PASSWORD = "Password123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String UNVERIFIED_EMAIL = "not.verified@stu.adu.edu.tr";

    @BeforeEach
    void createUsers() {
        User verified = new User("Login Test", EMAIL, UserRole.STUDENT);
        verified.setPasswordHash(passwordEncoder.encode(PASSWORD));
        verified.setVerified(true);
        userRepository.save(verified);

        User unverified = new User("Not Verified", UNVERIFIED_EMAIL, UserRole.STUDENT);
        unverified.setPasswordHash(passwordEncoder.encode(PASSWORD));
        userRepository.save(unverified);
    }

    @Test
    void validCredentialsLogTheUserIn() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user(EMAIL).password(PASSWORD))
                .andExpect(authenticated().withUsername(EMAIL).withRoles("STUDENT"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void graduateCanChangeLoginOnlyAfterConfirmationAndKeepSchoolIdentity() throws Exception {
        String personal = "graduate@example.org";
        String id = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().getUserId();
        MockHttpSession session = loginSession();
        mockMvc.perform(post("/profile").session(session).with(csrf())
                        .param("fullName", "Login Test").param("graduated", "true"))
                .andExpect(redirectedUrl("/profile"));
        mockMvc.perform(post("/profile/email").session(session).with(csrf())
                        .param("address", personal).param("password", PASSWORD))
                .andExpect(redirectedUrl("/profile"));
        String code = (String) mockMvc.perform(get("/profile").session(session))
                .andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("demoCode");
        assertThat(code).matches("[0-9]{8}");
        mockMvc.perform(post("/profile/confirm").session(session).with(csrf()).param("code", "00000000"))
                .andExpect(redirectedUrl("/profile"));
        assertThat(userRepository.findByPersonalEmailIgnoreCase(personal)).isEmpty();
        mockMvc.perform(post("/profile/confirm").session(session).with(csrf()).param("code", code))
                .andExpect(redirectedUrl("/profile"));
        User graduate = userRepository.findByPersonalEmailIgnoreCase(personal).orElseThrow();
        assertThat(graduate.getUserId()).isEqualTo(id);
        assertThat(graduate.getEmail()).isEqualTo(EMAIL);
        assertThat(graduate.isVerified()).isTrue();
        assertThat(graduate.isGraduated()).isTrue();
        mockMvc.perform(formLogin("/login").userParameter("email").user(EMAIL).password(PASSWORD))
                .andExpect(unauthenticated());
        mockMvc.perform(formLogin("/login").userParameter("email").user(personal).password(PASSWORD))
                .andExpect(authenticated().withUsername(EMAIL).withRoles("STUDENT"));
    }

    @Test
    void wrongPasswordAndOtherSchoolAddressesCannotStartEmailChange() throws Exception {
        MockHttpSession session = loginSession();
        mockMvc.perform(post("/profile/email").session(session).with(csrf())
                        .param("address", "personal@example.org").param("password", "wrong"))
                .andExpect(redirectedUrl("/profile"));
        assertThat(session.getAttribute("profile.emailChange")).isNull();
        mockMvc.perform(post("/profile/email").session(session).with(csrf())
                        .param("address", "another@stu.adu.edu.tr").param("password", PASSWORD))
                .andExpect(redirectedUrl("/profile"));
        assertThat(session.getAttribute("profile.emailChange")).isNull();
    }

    private MockHttpSession loginSession() throws Exception {
        return (MockHttpSession) mockMvc.perform(formLogin("/login").userParameter("email").user(EMAIL).password(PASSWORD))
                .andExpect(authenticated()).andReturn().getRequest().getSession(false);
    }

    @Test
    void emailIsNotCaseSensitive() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("LOGIN.TEST@stu.adu.edu.tr").password(PASSWORD))
                .andExpect(authenticated());
    }

    @Test
    void wrongPasswordShowsAnError() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user(EMAIL).password("wrong-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void unknownEmailShowsAnError() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("nobody@stu.adu.edu.tr").password(PASSWORD))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void unverifiedAccountCannotLogIn() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user(UNVERIFIED_EMAIL).password(PASSWORD))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?unverified"));
    }

    @Test
    void unverifiedAccountWithWrongPasswordGetsTheNormalError() throws Exception {
        // the verification status is only revealed to someone who knows the password
        mockMvc.perform(formLogin("/login").userParameter("email").user(UNVERIFIED_EMAIL).password("wrong-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void usernameIsTheStoredLowerCaseEmail() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("  Login.Test@STU.adu.edu.tr ").password(PASSWORD))
                .andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        MvcResult login = mockMvc.perform(formLogin("/login").userParameter("email").user(EMAIL).password(PASSWORD))
                .andExpect(authenticated())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(post("/logout").with(csrf()).session(session))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?logout"));

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void projectPagesRedirectVisitorsToLogin() throws Exception {
        mockMvc.perform(get("/my-projects"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(get("/projects/any-id"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void publicPagesAreOpen() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());
    }
}
