package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** US-06, US-07, US-09 and US-10: a student creates and edits projects in the browser. */
class ProjectManagementIT extends BaseSeleniumIT {

    private static final String PASSWORD = "Test-Sifre-123";

    @Autowired private UserRepository users;
    @Autowired private ProjectRepository projects;
    @Autowired private PasswordEncoder passwords;

    private final List<User> accounts = new ArrayList<>();
    private User owner;

    @BeforeEach
    void signInAsOwner() {
        owner = createStudent("Proje Sahibi");
        signIn(owner);
    }

    @AfterEach
    void deleteTestData() {
        accounts.forEach(account -> projects.deleteAll(projectsOf(account)));
        users.deleteAll(accounts);
    }

    // ----- US-06 -----

    /** ST-13 (US-06, successful). */
    @Test
    void studentCreatesAProject() {
        createProject("Kampüs Enerji Ölçümü", "");

        assertThat(element(".project-item h2").getText()).isEqualTo("Kampüs Enerji Ölçümü");
        assertThat(element(".project-item .project-meta").getText()).contains("2026"); // derived from the start date
    }

    /** ST-14 (US-06, unsuccessful). */
    @Test
    void endDateBeforeTheStartDateIsRefused() {
        fillNewProject("Kampüs Enerji Ölçümü");
        setValue("#endDate", "2026-09-30");
        save();

        waitForText("#end-error", "Bitiş tarihi başlangıç tarihinden önce olamaz.");
        assertThat(projectsOf(owner)).isEmpty();
    }

    /** ST-15 (US-06, successful, boundary value): the text box accepts 2000 characters, so the server must too. */
    @Test
    void summaryWithALineBreakMayUseTheWholeLimit() {
        fillNewProject("Uzun özet");
        setValue("#summary", "a".repeat(1000) + "\n" + "b".repeat(998));
        element("#summary").sendKeys("cd"); // only the first letter fits
        assertThat(element("#summary").getDomProperty("value")).hasSize(2000).endsWith("bc");
        save();

        waitForText(".alert-success", "Proje oluşturuldu.");
    }

    // ----- US-07 -----

    /** ST-16 (US-07, successful). */
    @Test
    void ownerEditsAProject() {
        createProject("Eski Başlık", "");

        click(".my-project-actions a");
        element("#title").clear();
        element("#title").sendKeys("Yeni Başlık");
        save();

        waitForText(".alert-success", "Değişiklikler kaydedildi.");
        assertThat(element(".project-item h2").getText()).isEqualTo("Yeni Başlık");
    }

    /** ST-17 (US-07, unsuccessful). */
    @Test
    void anotherStudentCannotEditTheProject() {
        createProject("Kampüs Enerji Ölçümü", "");
        String editPage = "/my-projects/" + projectsOf(owner).get(0).getProjectId() + "/edit";
        open(editPage);
        assertThat(driver.findElements(By.id("title"))).hasSize(1); // the address is right

        driver.manage().deleteAllCookies();
        signIn(createStudent("Başka Öğrenci"));
        open(editPage);

        assertThat(driver.findElements(By.id("title"))).isEmpty();
        assertThat(driver.getPageSource()).doesNotContain("Kampüs Enerji Ölçümü");
    }

    // ----- US-09 -----

    /** ST-18 (US-09, successful). */
    @Test
    void facultyAndProjectTypeAreShownOnTheProject() {
        fillNewProject("Kampüs Enerji Ölçümü");
        selectText("#unitId", "Ziraat Fakültesi");
        selectText("#categoryId", "Araştırma Projesi");
        save();

        waitForText(".alert-success", "Proje oluşturuldu.");
        assertThat(element(".project-item").getText()).contains("Ziraat Fakültesi", "Araştırma Projesi");
    }

    /** ST-19 (US-09, unsuccessful): the browser check is switched off, so the server check is tested. */
    @Test
    void facultyAndProjectTypeAreRequired() {
        fillNewProject("Kampüs Enerji Ölçümü");
        select("#unitId", "");
        select("#categoryId", "");
        run("arguments[0].noValidate = true", element("form.project-form"));
        save();

        waitForText("#unit-error", "Bu alan zorunludur.");
        waitForText("#category-error", "Bu alan zorunludur.");
        assertThat(projectsOf(owner)).isEmpty();
    }

    // ----- US-10 -----

    /** ST-20 (US-10, successful). */
    @Test
    void keywordsAreAddedAndEditedLater() {
        createProject("Kampüs Enerji Ölçümü", "IoT, enerji, IoT");
        assertThat(keywordsOnTheProjectPage()).containsExactlyInAnyOrder("IoT", "enerji");

        open("/my-projects");
        click(".my-project-actions a");
        element("#keywords").clear();
        element("#keywords").sendKeys("ESP32");
        save();

        waitForText(".alert-success", "Değişiklikler kaydedildi.");
        assertThat(keywordsOnTheProjectPage()).containsExactly("ESP32");
    }

    /** ST-21 (US-10, unsuccessful, boundary value 255 + 1). */
    @Test
    void tooLongKeywordIsRefused() {
        fillNewProject("Kampüs Enerji Ölçümü");
        setValue("#keywords", "IoT, " + "k".repeat(256));
        save();

        waitForText("#keywords-error", "Her anahtar kelime en fazla 255 karakter olabilir.");
        assertThat(projectsOf(owner)).isEmpty();
    }

    // ----- steps -----

    private User createStudent(String name) {
        User student = new User(name, "e2e-" + UUID.randomUUID() + "@stu.adu.edu.tr", UserRole.STUDENT);
        student.setPasswordHash(passwords.encode(PASSWORD));
        student.setVerified(true);
        User saved = users.save(student);
        accounts.add(saved);
        return saved;
    }

    private void signIn(User user) {
        open("/login");
        element("#l-mail").sendKeys(user.getEmail());
        element("#l-pass").sendKeys(PASSWORD, Keys.ENTER);
        wait.until(browser -> !browser.getCurrentUrl().contains("/login"));
    }

    private List<Project> projectsOf(User user) {
        return projects.findByOwnerOrderByUpdatedDateDesc(user);
    }

    /** Fills every required field; the test changes what it needs and saves. */
    private void fillNewProject(String title) {
        open("/my-projects/new");
        element("#title").sendKeys(title);
        element("#summary").sendKeys("Kampüste enerji kullanımını izleyen proje");
        element("#purpose").sendKeys("Enerji kullanımını ölçmek");
        setValue("#startDate", "2026-10-01");
        selectText("#unitId", "Mühendislik Fakültesi");
        selectText("#categoryId", "Bitirme Projesi");
    }

    private void createProject(String title, String keywords) {
        fillNewProject(title);
        element("#keywords").sendKeys(keywords);
        save();
        waitForText(".alert-success", "Proje oluşturuldu.");
    }

    private List<String> keywordsOnTheProjectPage() {
        open("/projects/" + projectsOf(owner).get(0).getProjectId());
        return driver.findElements(By.cssSelector(".keyword-list li")).stream().map(WebElement::getText).toList();
    }

    private void save() {
        click("form.project-form button[type=submit]");
    }

    private void selectText(String css, String text) {
        new Select(element(css)).selectByVisibleText(text);
    }

    /** For date fields, whose typing order depends on the browser language, and for long texts. */
    private void setValue(String css, String value) {
        run("arguments[0].value = arguments[1]", element(css), value);
    }

    /** Scrolls without the smooth animation of the site, so that the element does not move during the click. */
    private void click(String css) {
        WebElement target = element(css);
        run("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'})", target);
        target.click();
    }

    private void waitForText(String css, String text) {
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.cssSelector(css), text));
    }

    private void run(String script, Object... arguments) {
        ((JavascriptExecutor) driver).executeScript(script, arguments);
    }
}
