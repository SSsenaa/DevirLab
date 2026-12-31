package com.devirlab.web;

import com.devirlab.auth.CurrentUserService;
import com.devirlab.auth.UniversityEmailPolicy;
import com.devirlab.auth.VerificationMailSender;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import com.devirlab.web.ProfileController.ChangeForm;
import com.devirlab.web.ProfileController.PasswordForm;
import com.devirlab.web.ProfileController.ProfileForm;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mail.MailSendException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ConcurrentModel;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** US-03 without a database or a mail server: both are Mockito test doubles. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // setUp describes a signed-in user and a working mail server
class ProfileControllerUnitTest {

    private static final String ADDRESS = "ayse@example.org";

    @Mock CurrentUserService current;
    @Mock UserRepository users;
    @Mock PasswordEncoder passwords;
    @Mock VerificationMailSender mail;

    private final User student = user(UserRole.STUDENT);
    private final MockHttpSession session = new MockHttpSession();
    private RedirectAttributesModelMap flash = new RedirectAttributesModelMap();
    private ProfileController controller;

    @BeforeEach
    void setUp() {
        when(current.requireCurrentUser()).thenReturn(student);
        when(passwords.matches("eski-sifre", "hash")).thenReturn(true);
        when(passwords.encode(anyString())).thenReturn("new-hash");
        when(mail.isMailConfigured()).thenReturn(true);
        when(users.changeLoginEmail(any(), any(), any())).thenReturn(1);
        controller = new ProfileController(current, users, passwords, mail,
                new UniversityEmailPolicy("adu.edu.tr"), false);
    }

    private static User user(UserRole role) {
        User user = new User("Ayşe Yılmaz", "ayse@stu.adu.edu.tr", role);
        ReflectionTestUtils.setField(user, "userId", "u1");
        user.setPasswordHash("hash");
        user.setVerified(true);
        return user;
    }

    /** Runs the same checks that Spring runs for @Valid. */
    private static BindingResult validate(Object form) {
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "form");
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            factory.getValidator().validate(form).forEach(violation ->
                    errors.rejectValue(violation.getPropertyPath().toString(), "invalid", violation.getMessage()));
        }
        return errors;
    }

    private String save(String name, String title) {
        ProfileForm form = new ProfileForm(name, title, null);
        return controller.save(form, validate(form), session, new ConcurrentModel(), flash);
    }

    private String changePassword(String next) {
        flash = new RedirectAttributesModelMap();
        PasswordForm form = new PasswordForm("eski-sifre", next, next);
        controller.changePassword(form, validate(form), flash);
        return (String) flash.getFlashAttributes().get("error");
    }

    private String requestChange(String address) {
        flash = new RedirectAttributesModelMap();
        ChangeForm form = new ChangeForm(address, "eski-sifre");
        controller.requestChange(form, validate(form), session, flash);
        return (String) flash.getFlashAttributes().get("error");
    }

    private String confirm(String code) {
        flash = new RedirectAttributesModelMap();
        controller.confirm(code, session, flash);
        return (String) flash.getFlashAttributes().get("error");
    }

    private String sentCode() {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mail).sendChangeCode(eq(ADDRESS), code.capture());
        return code.getValue();
    }

    @ParameterizedTest
    @CsvSource({"0, false", "1, true", "100, true", "101, false"})
    void fullNameLengthLimit(int length, boolean valid) {
        String name = "a".repeat(length);
        assertThat(save(name, null)).isEqualTo(valid ? "redirect:/profile" : "profile");
        if (valid) {
            verify(users).updateProfile("u1", name, null, false);
        } else {
            verify(users, never()).updateProfile(any(), any(), any(), anyBoolean());
        }
    }

    @ParameterizedTest
    @CsvSource({"0, true", "60, true", "61, false"})
    void academicTitleIsOptionalAndLimited(int length, boolean valid) {
        User advisor = user(UserRole.ACADEMIC_ADVISOR);
        when(current.requireCurrentUser()).thenReturn(advisor);
        String title = "a".repeat(length);
        assertThat(save("Mehmet Kaya", title)).isEqualTo(valid ? "redirect:/profile" : "profile");
        if (valid) {
            verify(users).updateProfile("u1", "Mehmet Kaya", length == 0 ? null : title, false);
        } else {
            verify(users, never()).updateProfile(any(), any(), any(), anyBoolean());
        }
    }

    @Test
    void aTitleSentByAStudentIsNotSaved() {
        save("Ayşe Demir", "Prof. Dr.");
        verify(users).updateProfile("u1", "Ayşe Demir", null, false);
    }

    @Test
    void unverifiedUserCannotEditTheProfile() {
        student.setVerified(false);
        assertThatThrownBy(() -> save("Ayşe Demir", null))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        verify(users, never()).updateProfile(any(), any(), any(), anyBoolean());
    }

    @ParameterizedTest
    @CsvSource({"a, 7, false", "a, 8, true", "a, 72, true", "a, 73, false", "ş, 36, true", "ş, 37, false"})
    void passwordLengthLimit(String letter, int length, boolean valid) {
        String error = changePassword(letter.repeat(length));
        if (valid) {
            assertThat(error).isNull();
            verify(users).updatePassword("u1", "new-hash");
        } else {
            assertThat(error).isNotNull();
            verify(users, never()).updatePassword(any(), any());
        }
    }

    @Test
    void loginEmailChangesOnlyWithTheCodeThatWasSent() {
        assertThat(requestChange(ADDRESS)).isNull();
        verify(users, never()).changeLoginEmail(any(), any(), any());

        assertThat(confirm(" " + sentCode() + " ")).isNull();

        verify(users).changeLoginEmail("u1", "ayse@stu.adu.edu.tr", ADDRESS);
        assertThat(confirm(sentCode())).contains("Yeni bir kod iste"); // a code works once
    }

    @Test
    void theFifthWrongCodeEndsTheChange() {
        requestChange(ADDRESS);
        for (int attempt = 1; attempt <= 4; attempt++) {
            assertThat(confirm("wrong")).isEqualTo("Kod hatalı. Tekrar dene.");
        }
        assertThat(confirm("wrong")).isEqualTo("Deneme hakkın doldu. Yeni bir kod iste.");
        assertThat(confirm(sentCode())).contains("Yeni bir kod iste");
        verify(users, never()).changeLoginEmail(any(), any(), any());
    }

    @Test
    void mailProblemsAreShownAndNothingIsPending() {
        doThrow(new MailSendException("down")).when(mail).sendChangeCode(any(), any());
        assertThat(requestChange(ADDRESS)).isEqualTo("Kod gönderilemedi. Lütfen tekrar dene.");
        when(mail.isMailConfigured()).thenReturn(false);
        assertThat(requestChange(ADDRESS)).isEqualTo("E-posta servisi şu anda kullanılamıyor.");
        assertThat(confirm("12345678")).contains("Yeni bir kod iste");
    }

    @Test
    void unusableAddressesGetNoCode() {
        when(users.existsByEmailIgnoreCase("taken@example.org")).thenReturn(true);
        assertThat(requestChange("not-an-address")).contains("Geçerli bir e-posta adresi");
        assertThat(requestChange("AYSE@stu.adu.edu.tr")).isEqualTo("Bu adresi zaten kullanıyorsun.");
        assertThat(requestChange("other@stu.adu.edu.tr")).contains("Kişisel e-posta adresini");
        assertThat(requestChange("taken@example.org")).isEqualTo("Bu adres başka bir hesaba bağlı.");
        verify(mail, never()).sendChangeCode(any(), any());
    }
}
