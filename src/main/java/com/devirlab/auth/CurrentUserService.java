package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * TASK-03: gives every part of the application the logged-in DevirLab User.
 * Example: project.setOwner(currentUserService.requireCurrentUser());
 */
@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** The logged-in user, or empty for visitors who are not logged in. */
    public Optional<User> getCurrentUser() {
        if (!isLoggedIn()) {
            return Optional.empty();
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByEmailIgnoreCase(authentication.getName());
    }

    /** True when someone is logged in (not an anonymous visitor). */
    public boolean isLoggedIn() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    /** The logged-in user; sends visitors to the login page if nobody is logged in. */
    public User requireCurrentUser() {
        return getCurrentUser()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Login required"));
    }
}
