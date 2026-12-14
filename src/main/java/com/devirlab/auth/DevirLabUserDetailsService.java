package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * TASK-03 (US-02): loads a DevirLab user by email for Spring Security login.
 * - The username is always the stored lower-case email, so Principal.getName() matches User.email.
 * - Accounts that have not verified their university email are disabled and cannot log in.
 */
@Service
public class DevirLabUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DevirLabUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String address = RegistrationService.normalizeEmail(email);
        User user = userRepository.findByEmailIgnoreCase(address)
                .or(() -> userRepository.findByPersonalEmailIgnoreCase(address))
                .filter(account -> account.getLoginEmail().equalsIgnoreCase(address))
                .orElseThrow(() -> new UsernameNotFoundException("No user with this email"));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPasswordHash())
                .roles(user.getRole().name()) // ROLE_STUDENT or ROLE_ACADEMIC_ADVISOR
                .disabled(!user.isVerified())
                .build();
    }
}
