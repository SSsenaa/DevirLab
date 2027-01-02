package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * US-01 Registration, without a database and without e-mail:
 * the user repository, the password encoder and the verification service are Mockito test doubles.
 */
@ExtendWith(MockitoExtension.class)
class RegistrationServiceUnitTest {

    @Mock UserRepository users;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailVerificationService verification;

    private RegistrationService service;

    @BeforeEach
    void setUp() {
        service = new RegistrationService(users, passwordEncoder, new UniversityEmailPolicy("adu.edu.tr"), verification);
    }

    @Test
    void newAccountIsSavedUnverifiedWithAHashedPasswordAndGetsAVerificationLink() {
        when(passwordEncoder.encode("Sifre1234")).thenReturn("$2a$10$hash");
        when(users.save(any(User.class))).thenAnswer(call -> call.getArgument(0));
        when(verification.sendVerification(any(User.class))).thenReturn("/verify?token=abc");

        RegistrationResult result = service.register(form("  Ayşe Yılmaz ", "  Ayse.Yilmaz@STU.adu.edu.tr ", UserRole.STUDENT,
                "Sifre1234", "Sifre1234"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        User user = saved.getValue();
        assertThat(user.getFullName()).isEqualTo("Ayşe Yılmaz");
        assertThat(user.getEmail()).isEqualTo("ayse.yilmaz@stu.adu.edu.tr");
        assertThat(user.getPasswordHash()).isEqualTo("$2a$10$hash");
        assertThat(user.isVerified()).isFalse();
        verify(verification).sendVerification(user);
        assertThat(result.getVerificationLink()).isEqualTo("/verify?token=abc");
    }

    @Test
    void advisorKeepsTheTrimmedTitleButAStudentDoesNot() {
        when(users.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        RegistrationForm advisor = form("Ali Demir", "ali.demir@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, "Sifre1234", "Sifre1234");
        advisor.setAcademicTitle("  Dr. Öğr. Üyesi ");
        RegistrationForm student = form("Can Ak", "can.ak@stu.adu.edu.tr", UserRole.STUDENT, "Sifre1234", "Sifre1234");
        student.setAcademicTitle("Prof. Dr.");

        assertThat(service.register(advisor).getUser().getAcademicTitle()).isEqualTo("Dr. Öğr. Üyesi");
        assertThat(service.register(student).getUser().getAcademicTitle()).isNull();
    }

    @Test
    void differentPasswordsAreRefusedAndNothingIsSaved() {
        RegistrationForm form = form("Ayşe Yılmaz", "ayse@stu.adu.edu.tr", UserRole.STUDENT, "Sifre1234", "Sifre12345");

        assertThatThrownBy(() -> service.register(form))
                .isInstanceOfSatisfying(RegistrationException.class, error -> {
                    assertThat(error.getField()).isEqualTo("confirmPassword");
                    assertThat(error.getMessage()).isEqualTo("Şifreler eşleşmiyor.");
                });
        verify(users, never()).save(any());
        verifyNoInteractions(verification);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ayse@gmail.com", "ayse@adu.edu.tr.example.com", "ayse@fakeadu.edu.tr", "ayse@", "@adu.edu.tr"})
    void addressOutsideTheUniversityIsRefused(String email) {
        assertThatThrownBy(() -> service.register(form("Ayşe Yılmaz", email, UserRole.STUDENT, "Sifre1234", "Sifre1234")))
                .isInstanceOfSatisfying(RegistrationException.class, error -> {
                    assertThat(error.getField()).isEqualTo("email");
                    assertThat(error.getMessage()).isEqualTo("Üniversite e-posta adresini kullan (@adu.edu.tr).");
                });
        verify(users, never()).save(any());
        verifyNoInteractions(verification);
    }

    @Test
    void addressThatIsAlreadyRegisteredIsRefused() {
        when(users.existsByEmailIgnoreCase("ayse@stu.adu.edu.tr")).thenReturn(true);

        assertThatThrownBy(() -> service.register(form("Ayşe Yılmaz", "AYSE@stu.adu.edu.tr", UserRole.STUDENT, "Sifre1234", "Sifre1234")))
                .isInstanceOfSatisfying(RegistrationException.class, error -> {
                    assertThat(error.getField()).isEqualTo("email");
                    assertThat(error.getMessage()).isEqualTo("Bu e-posta adresiyle kayıtlı bir hesap zaten var.");
                });
        verify(users, never()).save(any());
        verifyNoInteractions(verification);
    }

    @Test
    void passwordOfExactly72BytesIsAcceptedAndOneByteMoreIsRefused() {
        when(users.save(any(User.class))).thenAnswer(call -> call.getArgument(0));
        String limit = "a".repeat(72);
        String tooLong = "ş".repeat(36) + "a"; // ş takes 2 bytes: 73 bytes

        assertThat(service.register(form("Ayşe Yılmaz", "ayse@stu.adu.edu.tr", UserRole.STUDENT, limit, limit)).getUser())
                .isNotNull();
        assertThatThrownBy(() -> service.register(form("Can Ak", "can@stu.adu.edu.tr", UserRole.STUDENT, tooLong, tooLong)))
                .isInstanceOfSatisfying(RegistrationException.class,
                        error -> assertThat(error.getField()).isEqualTo("password"));
    }

    private static RegistrationForm form(String fullName, String email, UserRole role, String password, String confirmPassword) {
        RegistrationForm form = new RegistrationForm();
        form.setFullName(fullName);
        form.setEmail(email);
        form.setRole(role);
        form.setPassword(password);
        form.setConfirmPassword(confirmPassword);
        return form;
    }
}
