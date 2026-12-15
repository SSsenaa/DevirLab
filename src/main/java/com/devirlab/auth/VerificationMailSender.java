package com.devirlab.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * TASK-02: sends the verification link by email when SMTP is configured (spring.mail.host …).
 * The link itself is never written to the log: whoever has it can verify the account.
 */
@Component
public class VerificationMailSender {

    private static final Logger log = LoggerFactory.getLogger(VerificationMailSender.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    public VerificationMailSender(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    /** True when a mail server is configured, so real emails can be sent. */
    public boolean isMailConfigured() {
        return mailSenderProvider.getIfAvailable() != null;
    }

    public void sendChangeCode(String address, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(address);
        message.setSubject("DevirLab giriş adresi değişikliği");
        message.setText("Yeni e-posta adresini doğrulamak için Profilim sayfasına " + code
                + " kodunu gir. Kod 10 dakika geçerlidir. Bu işlemi sen başlatmadıysan mesajı yok say.");
        mailSenderProvider.getObject().send(message);
    }

    public void send(String toEmail, String fullName, String verificationLink, long validityHours) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            return; // no SMTP configured (demo): the link is only offered on the registration result page
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("DevirLab - üniversite e-postanı doğrula");
        message.setText("Merhaba " + fullName + ",\n\n"
                + "DevirLab hesabını doğrulamak için aşağıdaki bağlantıyı aç:\n"
                + verificationLink + "\n\n"
                + "Bağlantı " + validityHours + " saat geçerlidir.\n\nDevirLab");
        try {
            mailSender.send(message);
        } catch (MailException e) {
            // no address or link in the log, only the error type
            log.warn("Verification email could not be sent: {}", e.getClass().getSimpleName());
        }
    }
}
