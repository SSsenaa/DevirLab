package com.devirlab.e2e;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

/**
 * Helpers for the system tests of user and access control (US-01, US-02, US-19, US-20):
 * accounts and projects are saved straight into the test database, the steps under test go through the browser.
 * The test database is shared by all system tests, so every account and project gets a unique name.
 */
abstract class SeleniumAccounts extends BaseSeleniumIT {

    static final String PASSWORD = "Selenium123";

    @Autowired
    protected UserRepository users;
    @Autowired
    protected ProjectRepository projects;
    @Autowired
    private AcademicUnitRepository units;
    @Autowired
    private CategoryRepository categories;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /** An address no other test uses, e.g. "giris.1735582812345@stu.adu.edu.tr". */
    protected static String uniqueEmail(String prefix) {
        return prefix + "." + System.nanoTime() + "@stu.adu.edu.tr";
    }

    /** A verified student who can log in with {@link #PASSWORD}. */
    protected User verifiedStudent(String fullName) {
        User user = new User(fullName, uniqueEmail("selenium"), UserRole.STUDENT);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setVerified(true);
        return users.save(user);
    }

    protected Project project(User owner, String title, VisibilityLevel level) {
        Project project = new Project();
        project.setTitle(title);
        project.setSummary("Özet: " + title);
        project.setPurpose("Amaç: " + title);
        project.setStartDate(LocalDate.of(2025, 2, 10));
        project.setOwner(owner);
        project.setAcademicUnit(units.save(new AcademicUnit("Selenium Birimi " + System.nanoTime())));
        project.setCategory(categories.save(new Category("Selenium Türü " + System.nanoTime())));
        project.setVisibilitySetting(new VisibilitySetting(level));
        return projects.save(project);
    }

    /** Logs in through the login form and waits until the login page is left. */
    protected void logIn(String email, String password) {
        open("/login");
        element("#l-mail").sendKeys(email);
        element("#l-pass").sendKeys(password);
        element("#f-login .go").click();
        wait.until(browser -> !browser.getCurrentUrl().endsWith("/login"));
    }

    /** Waits until the element is on the page and visible (the page may still be loading after a click). */
    protected WebElement shown(String css) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
    }

    /** Radio buttons are styled, so they are chosen the way a click on their label would choose them. */
    protected void choose(String css) {
        WebElement radio = element(css);
        ((JavascriptExecutor) driver).executeScript("arguments[0].click();", radio);
    }
}
