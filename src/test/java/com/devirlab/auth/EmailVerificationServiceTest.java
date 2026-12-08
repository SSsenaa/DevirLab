package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** US-01: the account is marked verified only after the university email is verified (TASK-02). */
@SpringBootTest
@Transactional
class EmailVerificationServiceTest {

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private EmailVerificationService emailVerificationService;

    @Autowired
    private EmailVerificationTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    private static String tokenOf(String link) {
        return link.substring(link.indexOf("token=") + "token=".length());
    }

    private RegistrationResult registerStudent(String email) {
        return registrationService.register(
                RegistrationServiceTest.form("Test Student", email, UserRole.STUDENT, null));
    }

    @Test
    void validTokenVerifiesTheAccount() {
        RegistrationResult result = registerStudent("verify.me@stu.adu.edu.tr");
        String token = tokenOf(result.getVerificationLink());

        assertThat(emailVerificationService.verify(token)).isEqualTo(VerificationResult.VERIFIED);

        User user = userRepository.findById(result.getUser().getUserId()).orElseThrow();
        assertThat(user.isVerified()).isTrue();
        assertThat(tokenRepository.findByToken(token)).isEmpty(); // one-time link
    }

    @Test
    void usedTokenCannotBeUsedAgain() {
        String token = tokenOf(registerStudent("twice@stu.adu.edu.tr").getVerificationLink());
        emailVerificationService.verify(token);

        assertThat(emailVerificationService.verify(token)).isEqualTo(VerificationResult.INVALID);
    }

    @Test
    void unknownOrEmptyTokenIsInvalid() {
        assertThat(emailVerificationService.verify("not-a-real-token")).isEqualTo(VerificationResult.INVALID);
        assertThat(emailVerificationService.verify(" ")).isEqualTo(VerificationResult.INVALID);
        assertThat(emailVerificationService.verify(null)).isEqualTo(VerificationResult.INVALID);
    }

    @Test
    void expiredTokenDoesNotVerify() {
        User user = registerStudent("late@stu.adu.edu.tr").getUser();
        tokenRepository.save(new EmailVerificationToken(user, "expired-token", LocalDateTime.now().minusMinutes(1)));

        assertThat(emailVerificationService.verify("expired-token")).isEqualTo(VerificationResult.EXPIRED);
        assertThat(userRepository.findById(user.getUserId()).orElseThrow().isVerified()).isFalse();
    }

    @Test
    void resendReplacesTheOldLink() {
        RegistrationResult result = registerStudent("resend@stu.adu.edu.tr");
        String oldToken = tokenOf(result.getVerificationLink());

        String newLink = emailVerificationService.resendVerification("RESEND@stu.adu.edu.tr").orElseThrow();

        assertThat(tokenRepository.findByToken(oldToken)).isEmpty();
        assertThat(emailVerificationService.verify(tokenOf(newLink))).isEqualTo(VerificationResult.VERIFIED);
    }

    @Test
    void resendDoesNothingForUnknownOrVerifiedEmail() {
        assertThat(emailVerificationService.resendVerification("nobody@stu.adu.edu.tr")).isEmpty();

        String token = tokenOf(registerStudent("done@stu.adu.edu.tr").getVerificationLink());
        emailVerificationService.verify(token);
        assertThat(emailVerificationService.resendVerification("done@stu.adu.edu.tr")).isEmpty();
    }
}
