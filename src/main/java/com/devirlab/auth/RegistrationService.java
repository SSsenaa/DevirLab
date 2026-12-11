package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * TASK-01 (US-01): registers a new user with university email, personal information and role.
 * TASK-02 (US-01): registration validation (university email, unique email, password match)
 * and sending the verification link. New accounts always start with isVerified = false.
 */
@Service
@Transactional
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UniversityEmailPolicy universityEmailPolicy;
    private final EmailVerificationService emailVerificationService;

    public RegistrationService(UserRepository userRepository,
                               PasswordEncoder passwordEncoder,
                               UniversityEmailPolicy universityEmailPolicy,
                               EmailVerificationService emailVerificationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.universityEmailPolicy = universityEmailPolicy;
        this.emailVerificationService = emailVerificationService;
    }

    public RegistrationResult register(RegistrationForm form) {
        validate(form);

        User user = new User(form.getFullName().trim(), normalizeEmail(form.getEmail()), form.getRole());

        // academicTitle is optional and only kept for academic advisors
        if (form.getRole() == UserRole.ACADEMIC_ADVISOR && StringUtils.hasText(form.getAcademicTitle())) {
            user.setAcademicTitle(form.getAcademicTitle().trim());
        }

        user.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        user.setVerified(false);
        User saved = userRepository.save(user);

        String link = emailVerificationService.sendVerification(saved);
        return new RegistrationResult(saved, link);
    }

    /** Business rules that the bean validation annotations cannot check. */
    void validate(RegistrationForm form) {
        String email = normalizeEmail(form.getEmail());

        if (form.getPassword() == null || !form.getPassword().equals(form.getConfirmPassword())) {
            throw new RegistrationException("confirmPassword", "Şifreler eşleşmiyor.");
        }
        if (LengthSafeBCryptPasswordEncoder.isTooLong(form.getPassword())) {
            throw new RegistrationException("password",
                    "Şifre çok uzun. Türkçe harfler (ş, ğ, ü…) iki karakter yer kapladığı için daha kısa bir şifre seç.");
        }
        if (!universityEmailPolicy.isUniversityEmail(email)) {
            throw new RegistrationException("email",
                    "Üniversite e-posta adresini kullan (@" + universityEmailPolicy.getUniversityDomain() + ").");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new RegistrationException("email", "Bu e-posta adresiyle kayıtlı bir hesap zaten var.");
        }
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
