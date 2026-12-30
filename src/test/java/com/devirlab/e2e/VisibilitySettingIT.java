package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.assertj.core.api.Assertions.assertThat;

/** US-19 Project Visibility Settings. */
class VisibilitySettingIT extends SeleniumAccounts {

    /** ST-24: the owner changes the visibility level of the project. */
    @Test
    void ownerChangesTheVisibilityLevel() {
        User owner = verifiedStudent("Selenium Proje Sahibi");
        Project project = project(owner, "Selenium Görünürlük Projesi", VisibilityLevel.PUBLIC);

        logIn(owner.getEmail(), PASSWORD);
        open("/my-projects/" + project.getProjectId() + "/visibility");
        choose("input[name=visibilityLevel][value=APPROVAL_REQUIRED]");
        element("form.project-form button[type=submit]").click();

        wait.until(browser -> browser.getCurrentUrl().endsWith("/my-projects"));
        assertThat(shown(".alert-success").getText()).isEqualTo("Görünürlük ayarı kaydedildi.");
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getVisibilityLevel())
                .isEqualTo(VisibilityLevel.APPROVAL_REQUIRED);
    }

    /** ST-25: another student cannot open the visibility page of someone else's project. */
    @Test
    void otherStudentCannotChangeTheVisibilityLevel() {
        User owner = verifiedStudent("Selenium Başka Sahip");
        User other = verifiedStudent("Selenium Başka Öğrenci");
        Project project = project(owner, "Selenium Başkasının Projesi", VisibilityLevel.PUBLIC);

        logIn(other.getEmail(), PASSWORD);
        open("/my-projects/" + project.getProjectId() + "/visibility");

        assertThat(driver.getPageSource()).contains("404");
        assertThat(driver.findElements(By.cssSelector("input[name=visibilityLevel]"))).isEmpty();
        assertThat(projects.findById(project.getProjectId()).orElseThrow().getVisibilityLevel())
                .isEqualTo(VisibilityLevel.PUBLIC);
    }
}
