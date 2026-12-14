package com.devirlab.web;

import com.devirlab.auth.CurrentUserService;
import com.devirlab.auth.UniversityEmailPolicy;
import com.devirlab.auth.VerificationMailSender;
import com.devirlab.domain.User;
import com.devirlab.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;

@Controller
@RequestMapping("/profile")
public class ProfileController {
    private static final String PENDING = "profile.emailChange";
    private static final String RETURN = "redirect:/profile";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final CurrentUserService current;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final VerificationMailSender mail;
    private final UniversityEmailPolicy university;
    private final boolean demo;

    public ProfileController(CurrentUserService current, UserRepository users, PasswordEncoder passwords,
                             VerificationMailSender mail, UniversityEmailPolicy university,
                             @Value("${devirlab.verification.show-link-on-page:false}") boolean demo) {
        this.current = current;
        this.users = users;
        this.passwords = passwords;
        this.mail = mail;
        this.university = university;
        this.demo = demo && !mail.isMailConfigured();
    }

    record ChangeForm(@NotBlank @Email @Size(max = 254) String address, @NotBlank String password) {}

    private record Pending(String userId, String previous, String address, String code, Instant expires,
                           int attempts) {
        Pending retry() {
            return new Pending(userId, previous, address, code, expires, attempts - 1);
        }
    }

    private User verifiedStudent() {
        User user = current.requireCurrentUser();
        if (user.isAcademicAdvisor() || !user.isVerified() || !university.isUniversityEmail(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private Pending pending(HttpSession session, User user) {
        if (session.getAttribute(PENDING) instanceof Pending change
                && change.userId().equals(user.getUserId()) && change.previous().equals(user.getLoginEmail())
                && change.expires().isAfter(Instant.now())) {
            return change;
        }
        session.removeAttribute(PENDING);
        return null;
    }

    @GetMapping
    public String profile(HttpSession session, Model model) {
        User user = verifiedStudent();
        model.addAttribute("account", user);
        Pending change = pending(session, user);
        if (change != null) {
            model.addAttribute("pendingAddress", change.address());
            if (demo) model.addAttribute("demoCode", change.code());
        }
        return "profile";
    }

    @PostMapping("/status")
    public String status(@RequestParam boolean graduated, RedirectAttributes flash) {
        users.updateGraduation(verifiedStudent().getUserId(), graduated);
        flash.addFlashAttribute("notice", "Öğrencilik durumun güncellendi.");
        return RETURN;
    }

    @PostMapping("/email")
    public String requestChange(@Valid ChangeForm form, BindingResult errors,
                                HttpSession session, RedirectAttributes flash) {
        User user = verifiedStudent();
        if (errors.hasErrors()) return error(flash, "Geçerli bir e-posta adresi ve mevcut şifreni gir.");
        if (!passwords.matches(form.password(), user.getPasswordHash())) {
            return error(flash, "Mevcut şifren hatalı.");
        }
        String address = form.address().strip().toLowerCase(Locale.ROOT);
        if (address.equalsIgnoreCase(user.getLoginEmail())) return error(flash, "Bu adresi zaten kullanıyorsun.");
        boolean original = address.equalsIgnoreCase(user.getEmail());
        if (!original && university.isUniversityEmail(address)) {
            return error(flash, "Kişisel e-posta adresini veya ilk doğruladığın okul adresini gir.");
        }
        if (!original && (users.existsByEmailIgnoreCase(address)
                || users.findByPersonalEmailIgnoreCase(address).isPresent())) {
            return error(flash, "Bu adres başka bir hesaba bağlı.");
        }
        String code = Integer.toString(RANDOM.nextInt(10000000, 100000000));
        if (!demo) {
            if (!mail.isMailConfigured()) return error(flash, "E-posta servisi şu anda kullanılamıyor.");
            try {
                mail.sendChangeCode(address, code);
            } catch (MailException e) {
                return error(flash, "Kod gönderilemedi. Lütfen tekrar dene.");
            }
        }
        session.setAttribute(PENDING, new Pending(user.getUserId(), user.getLoginEmail(), address,
                code, Instant.now().plusSeconds(600), 5));
        return RETURN;
    }

    @PostMapping("/confirm")
    public String confirm(@RequestParam String code, HttpSession session, RedirectAttributes flash) {
        User user = verifiedStudent();
        Pending change;
        synchronized (session) {
            change = pending(session, user);
            if (change == null) return error(flash, "Kodun süresi dolmuş olabilir. Yeni bir kod iste.");
            session.removeAttribute(PENDING);
            if (!change.code().equals(code.strip())) {
                if (change.attempts() == 1) return error(flash, "Deneme hakkın doldu. Yeni bir kod iste.");
                session.setAttribute(PENDING, change.retry());
                return error(flash, "Kod hatalı. Tekrar dene.");
            }
        }
        String personal = change.address().equalsIgnoreCase(user.getEmail()) ? null : change.address();
        try {
            if (users.changeLoginEmail(user.getUserId(), change.previous(), personal) != 1) {
                return error(flash, "Giriş adresin değişti. Lütfen tekrar dene.");
            }
        } catch (DataIntegrityViolationException e) {
            return error(flash, "Bu adres başka bir hesaba bağlı.");
        }
        flash.addFlashAttribute("notice", "E-posta adresin güncellendi. Sonraki girişinde yeni adresini kullan.");
        return RETURN;
    }

    @PostMapping("/cancel")
    public String cancel(HttpSession session) {
        session.removeAttribute(PENDING);
        return RETURN;
    }

    private String error(RedirectAttributes flash, String message) {
        flash.addFlashAttribute("error", message);
        return RETURN;
    }
}
