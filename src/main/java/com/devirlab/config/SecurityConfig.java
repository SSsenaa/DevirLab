package com.devirlab.config;

import com.devirlab.auth.DevirLabUserDetailsService;
import com.devirlab.auth.LengthSafeBCryptPasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.http.HttpMethod;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

/**
 * TASK-03 (US-02): authentication, logout and session management.
 *
 * - Open pages: home page (public gallery) and its cover images, login, registration, email verification, static files.
 * - Every other page, including all project pages, requires a logged-in user.
 * - Login uses the university email (stored in lower case) and the BCrypt password.
 * - Accounts whose university email is not verified cannot log in.
 * - Logout ends the session (invalidated, cookie deleted).
 * - Session management: new session id after login (session fixation protection),
 *   one active session per user; the older session expires.
 * - The H2 console stays limited to the "dev" profile (PR #2).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled) throws Exception {
        http
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(PathRequest.toStaticResources().atCommonLocations()).permitAll();
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers(PathRequest.toH2Console()).permitAll();
                    }
                    auth.requestMatchers(
                            antMatcher("/"),
                            antMatcher("/error"),
                            antMatcher("/app.webmanifest"),
                            antMatcher("/sw.js"),
                            antMatcher("/fonts/**"),
                            antMatcher("/gorsel-kaynaklari.html"),
                            antMatcher("/covers/**"), // CoverImageController checks the access to the project
                            antMatcher("/login"),
                            antMatcher("/register"),
                            antMatcher("/register/**"),
                            antMatcher("/verify"),
                            antMatcher("/verify/**")
                    ).permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/examples/*").permitAll();
                    auth.anyRequest().authenticated();
                })
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", false)
                        .failureHandler((request, response, exception) -> response.sendRedirect(
                                request.getContextPath()
                                        + (exception instanceof DisabledException ? "/login?unverified" : "/login?error")))
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())
                .sessionManagement(session -> session
                        .sessionFixation(fixation -> fixation.migrateSession())
                        .maximumSessions(1)
                        .expiredUrl("/login?expired"));

        if (h2ConsoleEnabled) {
            // Only with the "dev" profile: the H2 console needs frames and has no CSRF token.
            http
                    .csrf(csrf -> csrf.ignoringRequestMatchers(PathRequest.toH2Console()))
                    .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        }
        return http.build();
    }

    /**
     * Checks the password first and the account status afterwards, so the
     * "email not verified" message is only shown to someone who knows the password.
     */
    @Bean
    public DaoAuthenticationProvider authenticationProvider(DevirLabUserDetailsService userDetailsService,
                                                            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setPreAuthenticationChecks(user -> { });
        provider.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt that answers "wrong password" instead of failing for passwords over 72 bytes
        return new LengthSafeBCryptPasswordEncoder();
    }

    /** Lets Spring Security know when sessions end, needed for maximumSessions. */
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }
}
