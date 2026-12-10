package com.devirlab.experience;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.RequestStatus;
import com.devirlab.repository.AccessRequestRepository;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ExperienceFeedbackTests {
    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AccessRequestRepository requests;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;

    private User owner;
    private String path;

    @BeforeEach
    void setUp() throws Exception {
        projects.deleteAll();
        users.deleteAll();
        users.flush();
        User account = new User("Test user", "student@adu.edu.tr", UserRole.STUDENT);
        account.setPasswordHash("unused-by-mock-session");
        owner = users.save(account);
        String unitId = units.findAll().get(0).getUnitId();
        String categoryId = categories.findAll().get(0).getCategoryId();
        mvc.perform(post("/my-projects").with(user(owner.getEmail())).with(csrf())
                        .param("title", "Sensor network").param("summary", "A campus sensor study")
                        .param("purpose", "Measure energy use").param("startDate", "2026-11-27")
                        .param("unitId", unitId).param("categoryId", categoryId))
                .andExpect(redirectedUrl("/my-projects"));
        path = "/my-projects/" + projects.findAll().get(0).getProjectId() + "/experience";
    }

    private Project project() {
        return projects.findAll().get(0);
    }

    @Test
    void formExplainsThatEveryFieldIsOptional() throws Exception {
        mvc.perform(get(path).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tüm alanlar isteğe bağlı.")))
                .andExpect(content().string(containsString("Süreç ve zorluklar")))
                .andExpect(content().string(containsString("Dersler ve devam")));
    }

    @Test
    void emptyRecordCanBeSavedBecauseEveryFieldIsOptional() throws Exception {
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf()))
                .andExpect(redirectedUrl("/my-projects"));
        assertThat(project().getExperienceRecord()).isNotNull();
        assertThat(project().getExperienceRecord().getChallenges()).isNull();
    }

    @Test
    void firstSaveSaysTheRecordWasCreatedWithTheProjectTitle() throws Exception {
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("developmentProcess", "Önce prototipi kurduk."))
                .andExpect(redirectedUrl("/my-projects"))
                .andExpect(flash().attribute("notice", containsString("Sensor network")))
                .andExpect(flash().attribute("notice", containsString("oluşturuldu")));
    }

    @Test
    void realChangeSaysUpdatedAndRefreshesUpdatedDate() throws Exception {
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                .param("developmentProcess", "Önce prototipi kurduk."));
        Project before = project();
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("developmentProcess", "Önce prototipi kurduk.")
                        .param("lessonsLearned", "Kalibrasyonu erken yapın."))
                .andExpect(flash().attribute("notice", containsString("güncellendi")));
        assertThat(project().getUpdatedDate()).isAfter(before.getUpdatedDate());
    }

    @Test
    void sameContentAgainSaysNothingChangedAndKeepsUpdatedDate() throws Exception {
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                .param("developmentProcess", "Önce prototipi kurduk."));
        Project before = project();
        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("developmentProcess", "  Önce prototipi kurduk.  "))
                .andExpect(redirectedUrl("/my-projects"))
                .andExpect(flash().attribute("notice", "Bir değişiklik yapmadınız."));
        assertThat(project().getUpdatedDate()).isEqualTo(before.getUpdatedDate());
    }

    @Test
    @Transactional
    void continuationPointsAreSharedOnlyWithViewersWhoHaveProjectAccess() throws Exception {
        Project saved = project();
        String note = "Prototipin saha testini tamamlayın.";
        String visibilityPath = "/my-projects/" + saved.getProjectId() + "/visibility";
        String archive = "/?koleksiyon=kampus";

        mvc.perform(post(path).with(user(owner.getEmail())).with(csrf())
                        .param("continuationPoints", note))
                .andExpect(redirectedUrl("/my-projects"));

        mvc.perform(post(visibilityPath).with(user(owner.getEmail())).with(csrf())
                        .param("visibilityLevel", "APPROVAL_REQUIRED"))
                .andExpect(redirectedUrl("/my-projects"));

        mvc.perform(get(archive).with(user(owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sonraki adımlar")))
                .andExpect(content().string(containsString(note)));

        User reader = new User("Reader", "reader@adu.edu.tr", UserRole.STUDENT);
        reader.setPasswordHash("unused-by-mock-session");
        users.save(reader);

        mvc.perform(get(archive))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(note))));

        AccessRequest request = requests.save(
                new AccessRequest(reader, saved, "Projeyi incelemek istiyorum.")
        );

        mvc.perform(get(archive).with(user(reader.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(saved.getTitle())))
                .andExpect(content().string(not(containsString(note))));

        request.setRequestStatus(RequestStatus.APPROVED);
        requests.saveAndFlush(request);

        mvc.perform(get(archive).with(user(reader.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(note)));
    }
}