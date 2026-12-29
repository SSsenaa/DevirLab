package com.devirlab.e2e;

import com.devirlab.domain.ExperienceRecord;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** System tests that need accounts and projects. Everything created here is deleted after the test. */
abstract class SignedInSeleniumIT extends BaseSeleniumIT {

    private static final String PASSWORD = "Test-Sifre-123";

    @Autowired private UserRepository users;
    @Autowired private ProjectRepository projects;
    @Autowired private AcademicUnitRepository units;
    @Autowired private CategoryRepository categories;
    @Autowired private PasswordEncoder passwordEncoder;

    private final List<String> projectIds = new ArrayList<>();
    private final List<User> createdUsers = new ArrayList<>();

    @AfterEach
    void deleteTestData() {
        projectIds.forEach(projects::deleteById);
        users.deleteAll(createdUsers);
    }

    protected User createStudent(String name) {
        User student = new User(name, "e2e-" + UUID.randomUUID() + "@stu.adu.edu.tr", UserRole.STUDENT);
        student.setPasswordHash(passwordEncoder.encode(PASSWORD));
        student.setVerified(true);
        User saved = users.save(student);
        createdUsers.add(saved);
        return saved;
    }

    protected Project createProject(User owner, String title, VisibilityLevel level,
                                    Consumer<ExperienceRecord> experience) {
        Project project = new Project();
        project.setTitle(title);
        project.setSummary("Kampüste enerji kullanımını izleyen proje");
        project.setPurpose("Enerji kullanımını ölçmek");
        project.setStartDate(LocalDate.of(2026, 10, 1));
        project.setOwner(owner);
        project.setAcademicUnit(units.findByUnitName("Mühendislik Fakültesi").orElseThrow());
        project.setCategory(categories.findByCategoryName("Bitirme Projesi").orElseThrow());
        project.getVisibilitySetting().setVisibilityLevel(level);
        if (experience != null) {
            ExperienceRecord record = new ExperienceRecord(project);
            experience.accept(record);
            project.setExperienceRecord(record);
        }
        Project saved = projects.save(project);
        projectIds.add(saved.getProjectId());
        return saved;
    }

    protected void signIn(User user) {
        open("/login");
        element("#l-mail").sendKeys(user.getEmail());
        element("#l-pass").sendKeys(PASSWORD, Keys.ENTER);
        wait.until(browser -> !browser.getCurrentUrl().contains("/login"));
    }

    /** Jumps to the element before clicking: the site scrolls smoothly, which would leave it off screen. */
    protected void click(String css) {
        WebElement target = wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector(css)));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'})", target);
        target.click();
    }

    protected void waitForText(String css, String text) {
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.cssSelector(css), text));
    }

    protected String pageText() {
        return driver.findElement(By.tagName("body")).getText();
    }
}
