package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** US-24 Project Browsing and Details. */
class ProjectDetailIT extends SignedInSeleniumIT {

    /** ST-11 (successful): archive, then the preview, then the detail page. */
    @Test
    void studentOpensAProjectFromTheArchive() {
        Project project = createProject(createStudent("Proje Sahibi"), "Akıllı Sera",
                VisibilityLevel.PUBLIC, null);
        signIn(createStudent("Başka Öğrenci"));
        open("/?koleksiyon=kampus");

        click("#card-grid a.card-title[href$='/projects/" + project.getProjectId() + "']");
        click("#detail-title a");

        wait.until(browser -> browser.getCurrentUrl().endsWith("/projects/" + project.getProjectId()));
        assertThat(pageText()).contains("Akıllı Sera", "Kampüste enerji kullanımını izleyen proje");
    }

    /** ST-12 (unsuccessful): a team-only project is not shown to others. */
    @Test
    void teamOnlyProjectCannotBeOpenedByOthers() {
        User owner = createStudent("Proje Sahibi");
        Project project = createProject(owner, "Gizli Proje", VisibilityLevel.ADU_TEAM_ONLY, null);
        signIn(createStudent("Başka Öğrenci"));

        open("/projects/" + project.getProjectId());

        assertThat(pageText()).doesNotContain("Gizli Proje", "Kampüste enerji kullanımını izleyen proje");
    }
}
