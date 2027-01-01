package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import static org.assertj.core.api.Assertions.assertThat;

/** US-20 Project Access Control. */
class AccessControlIT extends SeleniumAccounts {

    /** ST-28: a signed-in student reads a PUBLIC project in full. */
    @Test
    void studentReadsAPublicProjectInFull() {
        User owner = verifiedStudent("Selenium Açık Proje Sahibi");
        User reader = verifiedStudent("Selenium Okuyucu");
        Project project = project(owner, "Selenium Açık Proje", VisibilityLevel.PUBLIC);

        logIn(reader.getEmail(), PASSWORD);
        open("/projects/" + project.getProjectId());

        assertThat(driver.getPageSource()).contains("Özet: Selenium Açık Proje");
        assertThat(driver.findElements(By.cssSelector(".detail-locked"))).isEmpty();
    }

    /** ST-29: a restricted project shows only basic information until access is approved. */
    @Test
    void restrictedProjectStaysLocked() {
        User owner = verifiedStudent("Selenium Kısıtlı Proje Sahibi");
        User reader = verifiedStudent("Selenium Meraklı Öğrenci");
        Project project = project(owner, "Selenium Kısıtlı Proje", VisibilityLevel.APPROVAL_REQUIRED);

        logIn(reader.getEmail(), PASSWORD);
        open("/projects/" + project.getProjectId());

        assertThat(shown(".detail-locked").isDisplayed()).isTrue();
        assertThat(driver.getPageSource()).doesNotContain("Özet: Selenium Kısıtlı Proje");
        // the button under the lock note (the side menu also has an "Erişim istekleri" link)
        WebElement requestButton = element(".detail-locked + p a.btn");
        assertThat(requestButton.getText()).isEqualTo("Erişim iste");
        assertThat(requestButton.getDomProperty("href"))
                .endsWith("/projects/" + project.getProjectId() + "/access-request");
    }
}
