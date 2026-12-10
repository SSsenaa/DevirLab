package com.devirlab.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * TASK-02: sends the verification link.
 * If SMTP is configured (spring.mail.host ...) a real email is sent.
 * The link is always written to the application log, so the flow also works in development.
 */
@Component
public class VerificationMailSender {

    private static final Logger log = LoggerFactory.getLogger(VerificationMailSender.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    public VerificationMailSender(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    public void send(String toEmail, String fullName, String verificationLink) {
        log.info("Verification link for {}: {}", toEmail, verificationLink);

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            return; // no SMTP configured (development)
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("DevirLab - üniversite e-postanı doğrula");
        message.setText("Merhaba " + fullName + ",\n\n"
                + "DevirLab hesabını doğrulamak için aşağıdaki bağlantıyı aç:\n"
                + verificationLink + "\n\n"
                + "Bağlantı 24 saat geçerlidir.\n\nDevirLab");
        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.warn("Verification email to {} could not be sent: {}", toEmail, e.getMessage());
        }
    }
}
