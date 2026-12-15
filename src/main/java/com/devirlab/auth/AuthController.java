package com.devirlab.auth;

import com.devirlab.domain.UserRole;
import jakarta.servlet.http.HttpSession;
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

    /** Session key: the account registered in this browser (email-free demo only). */
    static final String DEMO_REGISTERED_EMAIL = "devirlab.demoRegisteredEmail";

    private final RegistrationService registrationService;
    private final EmailVerificationService emailVerificationService;
    private final CurrentUserService currentUserService;
    private final boolean demoMode;

    public AuthController(RegistrationService registrationService,
                          EmailVerificationService emailVerificationService,
                          CurrentUserService currentUserService,
                          @Value("${devirlab.verification.show-link-on-page:false}") boolean demoMode) {
        this.registrationService = registrationService;
        this.emailVerificationService = emailVerificationService;
        this.currentUserService = currentUserService;
        this.demoMode = demoMode;
    }

    @ModelAttribute("roles")
    public UserRole[] roles() {
        return UserRole.values();
    }

    /** True in the email-free demo: pages say no email is sent and offer the activation button. */
    @ModelAttribute("demoMode")
    public boolean demoMode() {
        return demoMode;
    }

    @ModelAttribute("validityHours")
    public long validityHours() {
        return emailVerificationService.getTokenValidityHours();
    }

    // ---------- login (POST /login and POST /logout are handled by Spring Security) ----------

    @GetMapping("/login")
    public String showLoginForm(Model model) {
        if (currentUserService.getCurrentUser().isPresent()) {
            return "redirect:/";
        }
        model.addAttribute("form", new RegistrationForm());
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
                           HttpSession session,
                           RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/register";
        }
        try {
            RegistrationResult result = registrationService.register(form);
            String email = result.getUser().getEmail();
            redirectAttributes.addFlashAttribute("registeredEmail", email);
            if (demoMode) {
                // the activation button is shown only to the browser that created the account
                session.setAttribute(DEMO_REGISTERED_EMAIL, email);
                redirectAttributes.addFlashAttribute("verificationLink", result.getVerificationLink());
            }
            return "redirect:/register/success";
        } catch (RegistrationException e) {
            bindingResult.rejectValue(e.getField(), "registration", e.getMessage());
            return "auth/register";
        }
    }

    @GetMapping("/register/success")
    public String registrationSuccess(Model model) {
        // only right after a real registration; opened directly it goes back to the form
        if (!model.containsAttribute("registeredEmail")) {
            return "redirect:/register";
        }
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
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new ResendVerificationForm());
        }
        return "auth/resend-verification";
    }

    @PostMapping("/verify/resend")
    public String resend(@Valid @ModelAttribute("form") ResendVerificationForm form,
                         BindingResult bindingResult,
                         HttpSession session,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "auth/resend-verification";
        }
        String email = RegistrationService.normalizeEmail(form.getEmail());
        Object registeredHere = session.getAttribute(DEMO_REGISTERED_EMAIL);

        if (!demoMode) {
            emailVerificationService.resendVerification(email);
        } else if (email.equals(registeredHere)) {
            // demo: a new button only for the account created in this browser
            Optional<String> link = emailVerificationService.resendVerification(email);
            link.ifPresent(l -> redirectAttributes.addFlashAttribute("verificationLink", l));
        }
        // Same answer for every email, so the page does not reveal which accounts exist.
        // Redirect after POST: refreshing the page does not create another link.
        redirectAttributes.addFlashAttribute("sent", true);
        return "redirect:/verify/resend";
    }
}
