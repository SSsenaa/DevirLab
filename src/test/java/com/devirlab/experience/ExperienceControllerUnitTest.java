package com.devirlab.experience;

import com.devirlab.domain.ExperienceRecord;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.security.Principal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** US-15 to US-18, without a database: the repositories are Mockito test doubles. */
@ExtendWith(MockitoExtension.class)
class ExperienceControllerUnitTest {

    @Mock ProjectRepository projects;
    @Mock UserRepository users;
    @InjectMocks ExperienceController controller;

    private final Principal principal = () -> "owner@stu.adu.edu.tr";
    private final User owner = new User("Owner", "owner@stu.adu.edu.tr", UserRole.STUDENT);
    private final Project project = new Project();

    @BeforeEach
    void signedInOwner() {
        project.setTitle("Enerji");
        when(users.findByEmailIgnoreCase("owner@stu.adu.edu.tr")).thenReturn(Optional.of(owner));
    }

    private void ownsTheProject() {
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.of(project));
    }

    private String save(ExperienceForm form, RedirectAttributesModelMap redirect) {
        return controller.save("p1", form, new BeanPropertyBindingResult(form, "form"),
                principal, new ConcurrentModel(), redirect);
    }

    @Test
    void createsOneRecordAndStoresBlankTextAsNull() {
        ownsTheProject();

        save(new ExperienceForm("  Süreç  ", "   ", "", "Ders", "", ""), new RedirectAttributesModelMap());

        ExperienceRecord record = project.getExperienceRecord();
        assertThat(record.getDevelopmentProcess()).isEqualTo("Süreç");
        assertThat(record.getAttemptedMethods()).isNull();
        assertThat(record.getLessonsLearned()).isEqualTo("Ders");
        verify(projects).save(project);
    }

    @Test
    void savingTheSameTextAgainChangesNothing() {
        ownsTheProject();
        ExperienceRecord record = new ExperienceRecord(project);
        record.setChallenges("Zorluk");
        project.setExperienceRecord(record);
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

        save(new ExperienceForm("", "", "Zorluk", "", "", ""), redirect);

        assertThat(redirect.getFlashAttributes().get("noticeKind")).isEqualTo("info");
        verify(projects, never()).save(project);
    }

    @Test
    void someoneWhoIsNotTheOwnerGetsNotFound() {
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.form("p1", principal, new ConcurrentModel()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }
}
