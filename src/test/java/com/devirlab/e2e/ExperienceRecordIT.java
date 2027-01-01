package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;

import static org.assertj.core.api.Assertions.assertThat;

/** US-15, US-17 and US-18: the experience record of a project. */
class ExperienceRecordIT extends SignedInSeleniumIT {

    private static final String SAVE = "form.project-form button[type=submit]";

    private static String form(Project project) {
        return "/my-projects/" + project.getProjectId() + "/experience";
    }

    /** ST-05 (US-15, successful). */
    @Test
    void ownerCreatesTheExperienceRecord() {
        User owner = createStudent("Proje Sahibi");
        Project project = createProject(owner, "Enerji İzleme", VisibilityLevel.PUBLIC, null);
        signIn(owner);
        open(form(project));

        element("#developmentProcess").sendKeys("Önce prototip yaptık");
        element("#attemptedMethods").sendKeys("İki farklı sensör denedik");
        element("#challenges").sendKeys("Kalibrasyon uzun sürdü");
        click(SAVE);

        waitForText(".alert", "deneyim kaydı oluşturuldu");
        open(form(project));
        assertThat(element("#challenges").getDomProperty("value")).isEqualTo("Kalibrasyon uzun sürdü");
    }

    /** ST-06 (US-15, unsuccessful). */
    @Test
    void anotherStudentCannotOpenTheForm() {
        Project project = createProject(createStudent("Proje Sahibi"), "Enerji İzleme",
                VisibilityLevel.PUBLIC, null);
        signIn(createStudent("Başka Öğrenci"));

        open(form(project));

        assertThat(driver.findElements(By.cssSelector("#developmentProcess"))).isEmpty();
    }

    /** ST-07 (US-17, successful). */
    @Test
    void lessonsAndRecommendationsAppearOnTheProjectPage() {
        User owner = createStudent("Proje Sahibi");
        Project project = createProject(owner, "Enerji İzleme", VisibilityLevel.PUBLIC, null);
        signIn(owner);
        open(form(project));

        element("#lessonsLearned").sendKeys("Sensörü erken seçin");
        element("#recommendations").sendKeys("Haftalık test yapın");
        click(SAVE);
        waitForText(".alert", "deneyim kaydı oluşturuldu");

        open("/projects/" + project.getProjectId());
        assertThat(pageText()).contains("Sensörü erken seçin", "Haftalık test yapın");
    }

    /** ST-08 (US-17, unsuccessful, boundary value 5000 + 1). */
    @Test
    void tooLongTextIsRejected() {
        User owner = createStudent("Proje Sahibi");
        Project project = createProject(owner, "Enerji İzleme", VisibilityLevel.PUBLIC, null);
        signIn(owner);
        open(form(project));

        // The browser limit is removed so that the server check is tested.
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].removeAttribute('maxlength'); arguments[0].value = 'a'.repeat(5001);",
                element("#lessonsLearned"));
        click(SAVE);

        waitForText(".alert-error", "İşaretli alanları kontrol et");
    }

    /** ST-09 (US-18, successful). */
    @Test
    void continuationPointsAreShownToAViewerWithAccess() {
        Project project = createProject(createStudent("Proje Sahibi"), "Enerji İzleme",
                VisibilityLevel.PUBLIC, record -> record.setContinuationPoints("Mobil uygulama eklenebilir"));
        signIn(createStudent("Başka Öğrenci"));

        open("/projects/" + project.getProjectId());

        assertThat(pageText()).contains("Mobil uygulama eklenebilir");
    }

    /** ST-10 (US-18, unsuccessful). */
    @Test
    void continuationPointsAreHiddenWithoutAccess() {
        Project project = createProject(createStudent("Proje Sahibi"), "Enerji İzleme",
                VisibilityLevel.APPROVAL_REQUIRED,
                record -> record.setContinuationPoints("Mobil uygulama eklenebilir"));
        signIn(createStudent("Başka Öğrenci"));

        open("/projects/" + project.getProjectId());

        assertThat(pageText()).contains("Enerji İzleme").doesNotContain("Mobil uygulama eklenebilir");
    }

    /** ST-30 (US-17, boundary): a line break counts as one character, as in the text box (DEF-A01). */
    @Test
    void textAtTheLimitWithALineBreakIsAccepted() {
        User owner = createStudent("Proje Sahibi");
        Project project = createProject(owner, "Enerji İzleme", VisibilityLevel.PUBLIC, null);
        signIn(owner);
        open(form(project));

        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].value = 'a'.repeat(2499) + '\\n' + 'a'.repeat(2500);",
                element("#lessonsLearned"));
        click(SAVE);

        waitForText(".alert", "deneyim kaydı oluşturuldu");
    }

    /** ST-31 (US-17): the counter shows how many characters are used (DEF-A02). */
    @Test
    void counterShowsTheUsedCharacters() {
        User owner = createStudent("Proje Sahibi");
        Project project = createProject(owner, "Enerji İzleme", VisibilityLevel.PUBLIC, null);
        signIn(owner);
        open(form(project));

        assertThat(element("#lessonsLearned-count").getText()).isEqualTo("0 / 5000");
        element("#lessonsLearned").sendKeys("Sensör");

        assertThat(element("#lessonsLearned-count").getText()).isEqualTo("6 / 5000");
    }
}
