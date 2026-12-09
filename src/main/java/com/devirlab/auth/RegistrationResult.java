package com.devirlab.auth;

import com.devirlab.domain.User;

/** Registered user together with the verification link that was sent. */
public class RegistrationResult {

    private final User user;
    private final String verificationLink;

    public RegistrationResult(User user, String verificationLink) {
        this.user = user;
        this.verificationLink = verificationLink;
    }

    public User getUser() {
        return user;
    }

    public String getVerificationLink() {
        return verificationLink;
    }
}
