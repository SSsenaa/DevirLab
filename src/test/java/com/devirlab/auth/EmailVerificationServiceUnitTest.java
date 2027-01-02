package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * US-01 E-mail verification, without a database and without a mail server:
 * the token and user repositories and the mail sender are Mockito test doubles.
 */
@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceUnitTest {

    @Mock EmailVerificationTokenRepository tokens;
    @Mock UserRepository users;
    @Mock VerificationMailSender mailSender;

    private EmailVerificationService service;
    private final User user = new User("Ayşe Yılmaz", "ayse@stu.adu.edu.tr", UserRole.STUDENT);

    @BeforeEach
    void setUp() {
        service = new EmailVerificationService(tokens, users, mailSender, "https://devirlab.example/", 24);
    }

    @Test
    void sendingReplacesOldLinksAndMailsTheFullLinkValidFor24Hours() {
        LocalDateTime before = LocalDateTime.now();

        String path = service.sendVerification(user);

        verify(tokens).deleteByUser(user);
        ArgumentCaptor<EmailVerificationToken> saved = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokens).save(saved.capture());
        EmailVerificationToken token = saved.getValue();
        assertThat(path).isEqualTo("/verify?token=" + token.getToken());
        assertThat(token.getUser()).isSameAs(user);
        assertThat(token.getExpiresAt()).isBetween(before.plusHours(24), LocalDateTime.now().plusHours(24));
        verify(mailSender).send("ayse@stu.adu.edu.tr", "Ayşe Yılmaz", "https://devirlab.example" + path, 24);
    }

    @Test
    void validLinkVerifiesTheAccountAndCanBeUsedOnlyOnce() {
        EmailVerificationToken token = new EmailVerificationToken(user, "abc", LocalDateTime.now().plusHours(1));
        when(tokens.findByToken("abc")).thenReturn(Optional.of(token));

        assertThat(service.verify(" abc ")).isEqualTo(VerificationResult.VERIFIED);

        assertThat(user.isVerified()).isTrue();
        verify(users).save(user);
        verify(tokens).delete(token);
    }

    @Test
    void expiredLinkDoesNotVerifyTheAccount() {
        EmailVerificationToken token = new EmailVerificationToken(user, "old", LocalDateTime.now().minusMinutes(1));
        when(tokens.findByToken("old")).thenReturn(Optional.of(token));

        assertThat(service.verify("old")).isEqualTo(VerificationResult.EXPIRED);

        assertThat(user.isVerified()).isFalse();
        verify(users, never()).save(any());
        verify(tokens).delete(token);
    }

    @Test
    void linkOfAnAlreadyVerifiedAccountIsReportedAsSuch() {
        user.setVerified(true);
        EmailVerificationToken token = new EmailVerificationToken(user, "abc", LocalDateTime.now().plusHours(1));
        when(tokens.findByToken("abc")).thenReturn(Optional.of(token));

        assertThat(service.verify("abc")).isEqualTo(VerificationResult.ALREADY_VERIFIED);
        verify(users, never()).save(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void emptyLinkIsInvalid(String token) {
        assertThat(service.verify(token)).isEqualTo(VerificationResult.INVALID);
        verifyNoInteractions(tokens, users);
    }

    @Test
    void unknownLinkIsInvalid() {
        when(tokens.findByToken("unknown")).thenReturn(Optional.empty());

        assertThat(service.verify("unknown")).isEqualTo(VerificationResult.INVALID);
        verify(users, never()).save(any());
    }

    @Test
    void newLinkIsSentOnlyToAnUnverifiedAccount() {
        User verified = new User("Can Ak", "can@stu.adu.edu.tr", UserRole.STUDENT);
        verified.setVerified(true);
        when(users.findByEmailIgnoreCase("ayse@stu.adu.edu.tr")).thenReturn(Optional.of(user));
        when(users.findByEmailIgnoreCase("can@stu.adu.edu.tr")).thenReturn(Optional.of(verified));
        when(users.findByEmailIgnoreCase("nobody@stu.adu.edu.tr")).thenReturn(Optional.empty());

        assertThat(service.resendVerification(" AYSE@stu.adu.edu.tr "))
                .hasValueSatisfying(link -> assertThat(link).startsWith("/verify?token="));
        assertThat(service.resendVerification("can@stu.adu.edu.tr")).isEmpty();
        assertThat(service.resendVerification("nobody@stu.adu.edu.tr")).isEmpty();

        verify(mailSender).send(anyString(), anyString(), anyString(), anyLong());
    }
}
