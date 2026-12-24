package com.devirlab.web;

import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.security.Principal;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

@ControllerAdvice(basePackages = {"com.devirlab.web", "com.devirlab.project", "com.devirlab.experience", "com.devirlab.visibility", "com.devirlab.team", "com.devirlab.resource", "com.devirlab.access", "com.devirlab.bookmark"})
public class InterfaceModel {
    /** canManageProjects: only students create and manage projects (US-06), so only they see "Projelerim". */
    public record Viewer(String id, String name, String initials, String role, boolean canManageProjects) {}

    private final UserRepository users;
    private final boolean previewLogin;

    public InterfaceModel(UserRepository users, @Value("${devirlab.preview.login:false}") boolean previewLogin) {
        this.users = users;
        this.previewLogin = previewLogin;
    }

    @ModelAttribute("previewLogin")
    public boolean hasPreviewLogin() {
        return previewLogin;
    }

    @ModelAttribute("viewer")
    public Viewer viewer(Principal principal) {
        if (principal == null) return null;
        return users.findByEmailIgnoreCase(principal.getName()).map(user -> {
            String initials = Arrays.stream(user.getFullName().strip().split("\\s+"))
                    .filter(part -> !part.isEmpty()).limit(2)
                    .map(part -> part.substring(0, part.offsetByCodePoints(0, 1)))
                    .collect(Collectors.joining()).toUpperCase(Locale.forLanguageTag("tr"));
            return new Viewer(user.getUserId(), user.getFullName(), initials, user.getProfileLabel(),
                    user.getRole() == UserRole.STUDENT);
        }).orElse(null);
    }
}
