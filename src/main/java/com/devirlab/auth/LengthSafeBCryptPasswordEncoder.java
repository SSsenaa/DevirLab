package com.devirlab.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

/**
 * BCrypt only uses the first 72 BYTES of a password, and the current version refuses longer ones
 * with an exception. Turkish letters (ş, ğ, ü …) take 2 bytes, so 72 characters can be more than
 * 72 bytes. Registration rejects such passwords with a clear message (RegistrationService); at login
 * a too-long password is simply a wrong password instead of a server error.
 */
public class LengthSafeBCryptPasswordEncoder implements PasswordEncoder {

    public static final int MAX_PASSWORD_BYTES = 72;

    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();

    public static boolean isTooLong(CharSequence rawPassword) {
        return rawPassword != null
                && rawPassword.toString().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (isTooLong(rawPassword)) {
            throw new IllegalArgumentException("Password is longer than " + MAX_PASSWORD_BYTES + " bytes");
        }
        return delegate.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (isTooLong(rawPassword)) {
            return false;
        }
        return delegate.matches(rawPassword, encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return delegate.upgradeEncoding(encodedPassword);
    }
}
