package com.devirlab.e2e;

import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.assertj.core.api.Assertions.assertThat;

/** US-01 User Registration and Verification. */
class RegistrationIT extends SeleniumAccounts {

    /** ST-20: a student registers with a university address and activates the demo account. */
    @Test
    void studentRegistersAndActivatesTheAccount() {
        String email = uniqueEmail("kayit");
        open("/register");
        fillRegistration("Selenium Öğrenci", email);
        element("#f-reg .go").click();

        wait.until(browser -> browser.getCurrentUrl().endsWith("/register/success"));
        assertThat(shown("h1").getText()).isEqualTo("Demo hesabın oluşturuldu");
        assertThat(users.findByEmailIgnoreCase(email)).get().satisfies(user -> assertThat(user.isVerified()).isFalse());

        driver.findElement(By.linkText("Demo hesabımı etkinleştir")).click();

        wait.until(browser -> browser.getCurrentUrl().contains("/verify"));
        assertThat(shown(".alert-success").getText()).contains("Şimdi giriş yapabilirsin");
        assertThat(users.findByEmailIgnoreCase(email)).get().satisfies(user -> assertThat(user.isVerified()).isTrue());
    }

    /** ST-21: an address outside adu.edu.tr is refused and no account is created. */
    @Test
    void addressOutsideTheUniversityIsRefused() {
        String email = "selenium." + System.nanoTime() + "@gmail.com";
        open("/register");
        fillRegistration("Selenium Dış Kullanıcı", email);
        element("#f-reg .go").click();

        assertThat(shown("#r-mail-e").getText()).isEqualTo("Bu adres adu.edu.tr ile bitmiyor.");
        assertThat(driver.getCurrentUrl()).endsWith("/register");
        assertThat(users.findByEmailIgnoreCase(email)).isEmpty();
    }

    private void fillRegistration(String fullName, String email) {
        element("#r-name").sendKeys(fullName);
        element("#r-mail").sendKeys(email);
        choose("input[name=role][value=STUDENT]");
        element("#r-pass").sendKeys(PASSWORD);
        element("#confirmPassword").sendKeys(PASSWORD);
    }
}
