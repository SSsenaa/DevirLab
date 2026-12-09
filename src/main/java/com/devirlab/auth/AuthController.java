package com.devirlab.auth;

import com.devirlab.domain.UserRole;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

/** Registration and email verification (US-01), login page (US-02). */
@Controller
public class AuthController {

    private final RegistrationService registrationService;
    private final EmailVerificationService emailVerificationService;
    private final CurrentUserService currentUserService;
    private final boolean showVerificationLink;

    public AuthController(RegistrationService registrationService,
                          EmailVerificationService emailVerificationService,
                          CurrentUserService currentUserService,
                          @Value("${devirlab.verification.show-link-on-page:false}") boolean showVerificationLink) {
        this.registrationService = registrationService;
        this.emailVerificationService = emailVerificationService;
        this.currentUserService = currentUserService;
        this.showVerificationLink = showVerificationLink;
    }

    @ModelAttribute("roles")
    public UserRole[] roles() {
        return UserRole.values();
    }

    // ---------- login (POST /login and POST /logout are handled by Spring Security) ----------

    @GetMapping("/login")
    public String showLoginForm() {
        if (currentUserService.getCurrentUser().isPresent()) {
            return "redirect:/";
        }
        return "auth/login";
    }

    // ---------- registration ----------

    @GetMapping("/register")
    public String showRegistrationForm(Model model) {
        model.addAttribute("form", new RegistrationForm());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form,
                           BindingResult bindingResult,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/register";
        }
        try {
            RegistrationResult result = registrationService.register(form);
            redirectAttributes.addFlashAttribute("registeredEmail", result.getUser().getEmail());
            if (showVerificationLink) {
                redirectAttributes.addFlashAttribute("verificationLink", result.getVerificationLink());
            }
            return "redirect:/register/success";
        } catch (RegistrationException e) {
            bindingResult.rejectValue(e.getField(), "registration", e.getMessage());
            return "auth/register";
        }
    }

    @GetMapping("/register/success")
    public String registrationSuccess() {
        return "auth/register-success";
    }

    // ---------- email verification ----------

    @GetMapping("/verify")
    public String verify(@RequestParam(name = "token", required = false) String token, Model model) {
        model.addAttribute("result", emailVerificationService.verify(token));
        return "auth/verify-result";
    }

    @GetMapping("/verify/resend")
    public String showResendForm(Model model) {
        model.addAttribute("form", new ResendVerificationForm());
        return "auth/resend-verification";
    }

    @PostMapping("/verify/resend")
    public String resend(@Valid @ModelAttribute("form") ResendVerificationForm form,
                         BindingResult bindingResult,
                         Model model) {
        if (bindingResult.hasErrors()) {
            return "auth/resend-verification";
        }
        Optional<String> link = emailVerificationService.resendVerification(form.getEmail());
        // Same message for every email, so the page does not reveal which accounts exist.
        model.addAttribute("sent", true);
        if (showVerificationLink) {
            link.ifPresent(l -> model.addAttribute("verificationLink", l));
        }
        return "auth/resend-verification";
    }
}
