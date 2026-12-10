package com.devirlab.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * TASK-02: decides whether an email address belongs to the university (ADÜ).
 * Accepts the domain itself and its sub-domains, e.g. adu.edu.tr and stu.adu.edu.tr.
 */
@Component
public class UniversityEmailPolicy {

    private final String universityDomain;

    public UniversityEmailPolicy(@Value("${devirlab.university-email-domain:adu.edu.tr}") String universityDomain) {
        this.universityDomain = universityDomain.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isUniversityEmail(String email) {
        if (email == null) {
            return false;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        int at = normalized.lastIndexOf('@');
        if (at <= 0 || at == normalized.length() - 1) {
            return false;
        }
        String domain = normalized.substring(at + 1);
        return domain.equals(universityDomain) || domain.endsWith("." + universityDomain);
    }

    public String getUniversityDomain() {
        return universityDomain;
    }
}
