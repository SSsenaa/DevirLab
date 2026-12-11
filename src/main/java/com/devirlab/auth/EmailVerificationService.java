package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * TASK-02 (US-01): university email verification.
 * A user becomes verified (isVerified = true) only after opening the verification link.
 */
@Service
@Transactional
public class EmailVerificationService {

    static final String VERIFY_PATH = "/verify?token=";

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final VerificationMailSender mailSender;
    private final String configuredBaseUrl;
    private final long tokenValidityHours;

    public EmailVerificationService(EmailVerificationTokenRepository tokenRepository,
                                    UserRepository userRepository,
                                    VerificationMailSender mailSender,
                                    @Value("${devirlab.base-url:}") String configuredBaseUrl,
                                    @Value("${devirlab.verification.token-validity-hours:24}") long tokenValidityHours) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.configuredBaseUrl = configuredBaseUrl;
        this.tokenValidityHours = tokenValidityHours;
    }

    /**
     * Creates a new token (old ones are removed) and emails the full link when SMTP is configured.
     * Returns the link relative to the application ("/verify?token=…"), so it works on any server address.
     */
    public String sendVerification(User user) {
        tokenRepository.deleteByUser(user);

        String token = UUID.randomUUID().toString();
        tokenRepository.save(new EmailVerificationToken(user, token,
                LocalDateTime.now().plusHours(tokenValidityHours)));

        String path = VERIFY_PATH + token;
        mailSender.send(user.getEmail(), user.getFullName(), baseUrl() + path, tokenValidityHours);
        return path;
    }

    /** Opens a verification link. */
    public VerificationResult verify(String token) {
        if (token == null || token.isBlank()) {
            return VerificationResult.INVALID;
        }
        Optional<EmailVerificationToken> found = tokenRepository.findByToken(token.trim());
        if (found.isEmpty()) {
            return VerificationResult.INVALID;
        }

        EmailVerificationToken verificationToken = found.get();
        User user = verificationToken.getUser();

        if (user.isVerified()) {
            tokenRepository.delete(verificationToken);
            return VerificationResult.ALREADY_VERIFIED;
        }
        if (verificationToken.isExpired()) {
            tokenRepository.delete(verificationToken);
            return VerificationResult.EXPIRED;
        }

        user.setVerified(true);
        userRepository.save(user);
        tokenRepository.delete(verificationToken);
        return VerificationResult.VERIFIED;
    }

    /**
     * Creates a new link for an existing, not yet verified account and emails it.
     * Returns the relative link, or empty if there is nothing to send (unknown or already verified email).
     */
    public Optional<String> resendVerification(String email) {
        return userRepository.findByEmailIgnoreCase(RegistrationService.normalizeEmail(email))
                .filter(user -> !user.isVerified())
                .map(this::sendVerification);
    }

    public long getTokenValidityHours() {
        return tokenValidityHours;
    }

    /** devirlab.base-url if set, otherwise the address the current request came in on. */
    private String baseUrl() {
        if (StringUtils.hasText(configuredBaseUrl)) {
            return configuredBaseUrl.replaceAll("/+$", "");
        }
        if (RequestContextHolder.getRequestAttributes() != null) {
            return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        }
        return "http://localhost:8080";
    }
}
