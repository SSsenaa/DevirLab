package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFT-02 Security (non-functional requirement). Criteria:
 * all 6 pages for signed-in users send a visitor to the login page,
 * a page cannot be opened again after logout,
 * and no password is stored as plain text (0 plain-text passwords; only BCrypt hashes).
 */
class SecurityIT extends SignedInSeleniumIT {

    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void visitorIsSentToTheLoginPage() {
        Project project = createProject(createStudent("Güvenlik Sahibi"), "Güvenlik Projesi", VisibilityLevel.PUBLIC, null);
        List<String> pages = List.of("/my-projects", "/profile", "/bookmarks", "/access-requests/incoming", "/teams",
                "/my-projects/" + project.getProjectId() + "/visibility");

        for (String page : pages) {
            open(page);
            assertThat(driver.getCurrentUrl()).as(page).endsWith("/login");
        }
        System.out.printf("NFT-02 %d of %d pages for signed-in users sent the visitor to the login page%n",
                pages.size(), pages.size());
    }

    @Test
    void pagesCannotBeOpenedAfterLogout() {
        User student = createStudent("Güvenlik Çıkış");
        signIn(student);
        open("/my-projects");
        assertThat(driver.getCurrentUrl()).endsWith("/my-projects");

        click(".account-person");
        click(".account-options form button");
        wait.until(browser -> browser.getCurrentUrl().contains("/login?logout"));

        open("/my-projects");
        assertThat(driver.getCurrentUrl()).endsWith("/login");
    }

    @Test
    void passwordIsStoredOnlyAsAHash() {
        String email = "guvenlik." + System.nanoTime() + "@stu.adu.edu.tr";
        String password = "Guvenli-Sifre-2027";
        open("/register");
        element("#r-name").sendKeys("Güvenlik Kayıt");
        element("#r-mail").sendKeys(email);
        click("input[name=role][value=STUDENT]");
        element("#r-pass").sendKeys(password);
        element("#confirmPassword").sendKeys(password);
        click("#f-reg .go");
        wait.until(browser -> browser.getCurrentUrl().endsWith("/register/success"));

        User saved = users.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo(password).doesNotContain(password).startsWith("$2");
        assertThat(passwordEncoder.matches(password, saved.getPasswordHash())).isTrue();
        assertThat(driver.findElement(By.tagName("body")).getText()).doesNotContain(password);
    }
}
