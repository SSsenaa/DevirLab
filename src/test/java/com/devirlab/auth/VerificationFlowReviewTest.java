package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fixes from the Sprint 1 review of the registration and verification flow (MT-1 … MT-16). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class VerificationFlowReviewTest {

    private static final String EMAIL = "review.test@stu.adu.edu.tr";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MvcResult register(MockHttpSession session, String email) throws Exception {
        return mockMvc.perform(post("/register").with(csrf()).session(session)
                        .param("fullName", "Review Test")
                        .param("email", email)
                        .param("role", "STUDENT")
                        .param("password", "Password123")
                        .param("confirmPassword", "Password123"))
                .andExpect(redirectedUrl("/register/success"))
                .andReturn();
    }

    @Test
    void demoResultPageSaysNoEmailIsSentAndOffersTheButton() throws Exception {
        MvcResult result = register(new MockHttpSession(), EMAIL);
        String link = (String) result.getFlashMap().get("verificationLink");
        assertThat(link).startsWith("/verify?token="); // relative, works on any server (MT-11)

        mockMvc.perform(get("/register/success").flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("e-posta gönderilmez")))
                .andExpect(content().string(containsString("Demo hesabımı etkinleştir")))
                .andExpect(content().string(not(containsString("bağlantısı gönderdik"))));
    }

    @Test
    void successPageCannotBeOpenedWithoutRegistering() throws Exception {
        mockMvc.perform(get("/register/success"))
                .andExpect(redirectedUrl("/register"));
    }

    @Test
    void resendShowsTheButtonOnlyToTheBrowserThatRegistered() throws Exception {
        MockHttpSession sameBrowser = new MockHttpSession();
        register(sameBrowser, EMAIL);

        mockMvc.perform(post("/verify/resend").with(csrf()).session(new MockHttpSession()).param("email", EMAIL))
                .andExpect(redirectedUrl("/verify/resend"))
                .andExpect(flash().attribute("sent", true))
                .andExpect(flash().attributeCount(1)); // no link for another browser

        mockMvc.perform(post("/verify/resend").with(csrf()).session(sameBrowser).param("email", EMAIL))
                .andExpect(redirectedUrl("/verify/resend")) // redirect after POST: a refresh creates nothing
                .andExpect(flash().attributeExists("verificationLink"));
    }

    @Test
    void verificationLinkIsNotWrittenToTheLog(CapturedOutput output) throws Exception {
        MvcResult result = register(new MockHttpSession(), EMAIL);
        String link = (String) result.getFlashMap().get("verificationLink");

        assertThat(output.getAll()).doesNotContain(link.substring(link.indexOf("token=") + 6));
        assertThat(output.getAll()).doesNotContain(EMAIL);
    }

    @Test
    void afterVerificationTheUserIsSentToLoginAndAUsedLinkExplainsWhatToDo() throws Exception {
        MvcResult result = register(new MockHttpSession(), EMAIL);
        String link = (String) result.getFlashMap().get("verificationLink");

        mockMvc.perform(get(link))
                .andExpect(content().string(containsString("Şimdi giriş yapabilirsin")))
                .andExpect(content().string(containsString("href=\"/login\"")));

        mockMvc.perform(get(link)) // the same link again
                .andExpect(content().string(containsString("daha önce doğruladıysan")));
    }

    @Test
    void passwordOver72BytesIsRejectedAtRegistration() {
        RegistrationForm form = RegistrationServiceTest.form("Uzun Şifre", "long.pw@stu.adu.edu.tr", UserRole.STUDENT, null);
        String turkish = "ş".repeat(40); // 40 characters, 80 bytes
        form.setPassword(turkish);
        form.setConfirmPassword(turkish);

        assertThatThrownBy(() -> registrationService.register(form))
                .isInstanceOf(RegistrationException.class)
                .extracting("field").isEqualTo("password");
    }

    @Test
    void passwordOver72BytesAtLoginIsAWrongPasswordNotAServerError() throws Exception {
        User user = new User("Login Test", "login.long@stu.adu.edu.tr", UserRole.STUDENT);
        user.setPasswordHash(passwordEncoder.encode("Password123"));
        user.setVerified(true);
        userRepository.save(user);

        mockMvc.perform(formLogin("/login").userParameter("email").user("login.long@stu.adu.edu.tr").password("ğ".repeat(50)))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void academicTitleFieldIsHiddenForStudents() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(content().string(containsString("id=\"academicTitleField\" hidden=\"hidden\"")));
    }
}
