package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-01 acceptance criteria: TASK-01 + TASK-02. */
@SpringBootTest
@Transactional
class RegistrationServiceTest {

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    static RegistrationForm form(String fullName, String email, UserRole role, String academicTitle) {
        RegistrationForm form = new RegistrationForm();
        form.setFullName(fullName);
        form.setEmail(email);
        form.setRole(role);
        form.setAcademicTitle(academicTitle);
        form.setPassword("Password123");
        form.setConfirmPassword("Password123");
        return form;
    }

    @Test
    void registersStudentAsUnverifiedWithUniqueId() {
        RegistrationResult result = registrationService.register(
                form("Ayşe Yılmaz", "Ayse.Yilmaz@stu.adu.edu.tr", UserRole.STUDENT, null));

        User user = userRepository.findById(result.getUser().getUserId()).orElseThrow();
        assertThat(user.getUserId()).isNotBlank();
        assertThat(user.getFullName()).isEqualTo("Ayşe Yılmaz");
        assertThat(user.getEmail()).isEqualTo("ayse.yilmaz@stu.adu.edu.tr");
        assertThat(user.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(user.isVerified()).isFalse();
        assertThat(passwordEncoder.matches("Password123", user.getPasswordHash())).isTrue();
        assertThat(result.getVerificationLink()).contains("/verify?token=");
    }

    @Test
    void keepsAcademicTitleOnlyForAdvisors() {
        User advisor = registrationService.register(
                form("Mehmet Kaya", "mkaya@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, "Doç. Dr.")).getUser();
        User student = registrationService.register(
                form("Can Demir", "can.demir@stu.adu.edu.tr", UserRole.STUDENT, "Prof. Dr.")).getUser();

        assertThat(advisor.getAcademicTitle()).isEqualTo("Doç. Dr.");
        assertThat(student.getAcademicTitle()).isNull();
    }

    @Test
    void rejectsNonUniversityEmail() {
        assertThatThrownBy(() -> registrationService.register(
                form("Test User", "someone@gmail.com", UserRole.STUDENT, null)))
                .isInstanceOf(RegistrationException.class)
                .hasMessageContaining("Üniversite e-posta");
    }

    @Test
    void rejectsLookAlikeDomain() {
        assertThatThrownBy(() -> registrationService.register(
                form("Test User", "someone@fakeadu.edu.tr", UserRole.STUDENT, null)))
                .isInstanceOf(RegistrationException.class);
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() {
        registrationService.register(form("First", "dup@stu.adu.edu.tr", UserRole.STUDENT, null));

        assertThatThrownBy(() -> registrationService.register(
                form("Second", "DUP@stu.adu.edu.tr", UserRole.STUDENT, null)))
                .isInstanceOf(RegistrationException.class)
                .hasMessageContaining("zaten var");
    }

    @Test
    void rejectsPasswordMismatch() {
        RegistrationForm form = form("Test User", "mismatch@stu.adu.edu.tr", UserRole.STUDENT, null);
        form.setConfirmPassword("Different123");

        assertThatThrownBy(() -> registrationService.register(form))
                .isInstanceOf(RegistrationException.class)
                .extracting("field").isEqualTo("confirmPassword");
    }
}
