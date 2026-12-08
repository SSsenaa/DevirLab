package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * TASK-02 (US-01): university email verification.
 * A user becomes verified (isVerified = true) only after opening the emailed link.
 */
@Service
@Transactional
public class EmailVerificationService {

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final VerificationMailSender mailSender;
    private final String baseUrl;
    private final long tokenValidityHours;

    public EmailVerificationService(EmailVerificationTokenRepository tokenRepository,
                                    UserRepository userRepository,
                                    VerificationMailSender mailSender,
                                    @Value("${devirlab.base-url:http://localhost:8080}") String baseUrl,
                                    @Value("${devirlab.verification.token-validity-hours:24}") long tokenValidityHours) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.baseUrl = baseUrl;
        this.tokenValidityHours = tokenValidityHours;
    }

    /** Creates a new token (old ones are removed), emails the link and returns it. */
    public String sendVerification(User user) {
        tokenRepository.deleteByUser(user);

        String token = UUID.randomUUID().toString();
        tokenRepository.save(new EmailVerificationToken(user, token,
                LocalDateTime.now().plusHours(tokenValidityHours)));

        String link = baseUrl + "/verify?token=" + token;
        mailSender.send(user.getEmail(), user.getFullName(), link);
        return link;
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
     * Sends a new link to an existing, not yet verified account.
     * Returns the link, or empty if there is nothing to send (unknown or already verified email).
     */
    public Optional<String> resendVerification(String email) {
        return userRepository.findByEmailIgnoreCase(RegistrationService.normalizeEmail(email))
                .filter(user -> !user.isVerified())
                .map(this::sendVerification);
    }
}
