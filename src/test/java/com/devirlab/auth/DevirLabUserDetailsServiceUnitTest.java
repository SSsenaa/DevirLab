package com.devirlab.auth;

import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** US-02 Login: which accounts can sign in, without a database (the user repository is a Mockito test double). */
@ExtendWith(MockitoExtension.class)
class DevirLabUserDetailsServiceUnitTest {

    @Mock UserRepository users;
    @InjectMocks DevirLabUserDetailsService service;

    @Test
    void verifiedStudentCanSignInWithTheUniversityAddressInAnyLetterCase() {
        User student = user("ayse@stu.adu.edu.tr", UserRole.STUDENT, true);
        when(users.findByEmailIgnoreCase("ayse@stu.adu.edu.tr")).thenReturn(Optional.of(student));

        UserDetails details = service.loadUserByUsername("  AYSE@stu.adu.edu.tr ");

        assertThat(details.getUsername()).isEqualTo("ayse@stu.adu.edu.tr");
        assertThat(details.getPassword()).isEqualTo("$2a$10$hash");
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_STUDENT");
    }

    @Test
    void advisorGetsTheAdvisorRole() {
        when(users.findByEmailIgnoreCase("ali@adu.edu.tr")).thenReturn(Optional.of(user("ali@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true)));

        assertThat(service.loadUserByUsername("ali@adu.edu.tr").getAuthorities())
                .extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ACADEMIC_ADVISOR");
    }

    @Test
    void unverifiedAccountCannotSignIn() {
        when(users.findByEmailIgnoreCase("yeni@stu.adu.edu.tr")).thenReturn(Optional.of(user("yeni@stu.adu.edu.tr", UserRole.STUDENT, false)));

        assertThat(service.loadUserByUsername("yeni@stu.adu.edu.tr").isEnabled()).isFalse();
    }

    @Test
    void unknownAddressIsRefused() {
        when(users.findByEmailIgnoreCase("yok@stu.adu.edu.tr")).thenReturn(Optional.empty());
        when(users.findByPersonalEmailIgnoreCase("yok@stu.adu.edu.tr")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("yok@stu.adu.edu.tr")).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void afterChangingTheLoginAddressOnlyTheNewAddressWorks() {
        User student = user("ayse@stu.adu.edu.tr", UserRole.STUDENT, true);
        ReflectionTestUtils.setField(student, "personalEmail", "ayse@gmail.com");
        when(users.findByEmailIgnoreCase("ayse@stu.adu.edu.tr")).thenReturn(Optional.of(student));
        when(users.findByEmailIgnoreCase("ayse@gmail.com")).thenReturn(Optional.empty());
        when(users.findByPersonalEmailIgnoreCase("ayse@gmail.com")).thenReturn(Optional.of(student));

        assertThat(service.loadUserByUsername("ayse@gmail.com").getUsername()).isEqualTo("ayse@stu.adu.edu.tr");
        assertThatThrownBy(() -> service.loadUserByUsername("ayse@stu.adu.edu.tr")).isInstanceOf(UsernameNotFoundException.class);
    }

    private static User user(String email, UserRole role, boolean verified) {
        User user = new User("Test Kullanıcı", email, role);
        user.setPasswordHash("$2a$10$hash");
        user.setVerified(verified);
        return user;
    }
}
