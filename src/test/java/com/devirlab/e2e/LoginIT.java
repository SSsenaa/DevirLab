package com.devirlab.e2e;

import com.devirlab.domain.User;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.assertj.core.api.Assertions.assertThat;

/** US-02 User Login and Logout. */
class LoginIT extends SeleniumAccounts {

    /** ST-24: a verified student logs in and then logs out. */
    @Test
    void verifiedStudentLogsInAndOut() {
        User student = verifiedStudent("Selenium Giriş");

        logIn(student.getEmail(), PASSWORD);

        assertThat(shown(".account-name strong").getText()).isEqualTo("Selenium Giriş");

        element(".account-person").click();
        shown(".account-options form button").click();

        wait.until(browser -> browser.getCurrentUrl().contains("/login?logout"));
        assertThat(shown("#p-login .flash.ok").getText()).isEqualTo("Oturumun kapatıldı.");
    }

    /** ST-25: a wrong password shows an error and the user stays on the login page. */
    @Test
    void wrongPasswordIsRefused() {
        User student = verifiedStudent("Selenium Yanlış Şifre");

        open("/login");
        element("#l-mail").sendKeys(student.getEmail());
        element("#l-pass").sendKeys("YanlisSifre1");
        element("#f-login .go").click();

        wait.until(browser -> browser.getCurrentUrl().contains("/login?error"));
        assertThat(shown("#p-login .flash.bad").getText()).isEqualTo("E-posta veya şifre hatalı.");
        assertThat(driver.findElements(By.cssSelector(".account-menu"))).isEmpty();
    }
}
