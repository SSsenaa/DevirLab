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
 * New accounts always start with isVerified = false.
 */
@Service
@Transactional
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User register(RegistrationForm form) {
        User user = new User(form.getFullName().trim(), normalizeEmail(form.getEmail()), form.getRole());

        // academicTitle is optional and only kept for academic advisors
        if (form.getRole() == UserRole.ACADEMIC_ADVISOR && StringUtils.hasText(form.getAcademicTitle())) {
            user.setAcademicTitle(form.getAcademicTitle().trim());
        }

        user.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        user.setVerified(false);
        return userRepository.save(user);
    }

    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
