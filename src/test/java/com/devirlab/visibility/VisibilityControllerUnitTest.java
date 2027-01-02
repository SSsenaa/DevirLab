package com.devirlab.visibility;

import com.devirlab.domain.Project;
import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ConcurrentModel;
import org.springframework.validation.BindingResult;
import org.springframework.validation.DirectFieldBindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.security.Principal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * US-19 Project visibility settings, without a database:
 * the project and user repositories are Mockito test doubles.
 */
@ExtendWith(MockitoExtension.class)
class VisibilityControllerUnitTest {

    private static final String PAGE = "visibility/form";

    @Mock ProjectRepository projects;
    @Mock UserRepository users;
    @InjectMocks VisibilityController controller;

    private final User owner = user("u-owner", "sahip@stu.adu.edu.tr", UserRole.STUDENT);
    private final Principal principal = () -> "sahip@stu.adu.edu.tr";
    private final Project project = project();
    private final ConcurrentModel model = new ConcurrentModel();
    private final RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

    @Test
    @SuppressWarnings("unchecked")
    void ownerSeesTheCurrentLevelAndTheThreeChoices() {
        signedInOwnerWithProject();

        assertThat(controller.form("p1", principal, model)).isEqualTo(PAGE);

        assertThat(((VisibilityForm) model.getAttribute("form")).visibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);
        Map<VisibilityLevel, String> levels = (Map<VisibilityLevel, String>) model.getAttribute("levels");
        assertThat(levels).containsOnlyKeys(VisibilityLevel.values());
    }

    @Test
    void ownerChangesTheLevel() {
        signedInOwnerWithProject();
        VisibilityForm form = new VisibilityForm(VisibilityLevel.APPROVAL_REQUIRED);

        String view = controller.save("p1", form, errors(form), principal, model, redirect);

        assertThat(view).isEqualTo("redirect:/my-projects");
        assertThat(project.getVisibilityLevel()).isEqualTo(VisibilityLevel.APPROVAL_REQUIRED);
        assertThat(project.getUpdatedDate()).isNotNull();
        verify(projects).save(project);
        assertThat(redirect.getFlashAttributes().get("notice")).isEqualTo("Görünürlük ayarı kaydedildi.");
    }

    @Test
    void savingTheSameLevelDoesNotChangeTheProject() {
        signedInOwnerWithProject();
        VisibilityForm form = new VisibilityForm(VisibilityLevel.PUBLIC);

        assertThat(controller.save("p1", form, errors(form), principal, model, redirect)).isEqualTo("redirect:/my-projects");

        assertThat(project.getUpdatedDate()).isNull();
        verify(projects, never()).save(any());
    }

    @Test
    void teamOnlyLevelNeedsALinkedTeam() {
        signedInOwnerWithProject();
        VisibilityForm form = new VisibilityForm(VisibilityLevel.ADU_TEAM_ONLY);
        BindingResult errors = errors(form);

        assertThat(controller.save("p1", form, errors, principal, model, redirect)).isEqualTo(PAGE);

        assertThat(errors.hasFieldErrors("visibilityLevel")).isTrue();
        assertThat(model.getAttribute("teamError")).isEqualTo(
                "Bu seviyeyi seçmek için önce projeyi bir takıma bağla (Projeyi düzenle → Proje takımı).");
        assertThat(project.getVisibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);
        verify(projects, never()).save(any());
    }

    @Test
    void teamOnlyLevelIsSavedWhenTheProjectHasATeam() {
        signedInOwnerWithProject();
        project.setTeam(new Team("Takım", owner));
        VisibilityForm form = new VisibilityForm(VisibilityLevel.ADU_TEAM_ONLY);

        assertThat(controller.save("p1", form, errors(form), principal, model, redirect)).isEqualTo("redirect:/my-projects");

        assertThat(project.getVisibilityLevel()).isEqualTo(VisibilityLevel.ADU_TEAM_ONLY);
        verify(projects).save(project);
    }

    @Test
    void formWithoutAChoiceIsShownAgain() {
        signedInOwnerWithProject();
        VisibilityForm form = new VisibilityForm(null);
        BindingResult errors = errors(form);
        errors.rejectValue("visibilityLevel", "NotNull"); // what @Valid reports for an empty choice

        assertThat(controller.save("p1", form, errors, principal, model, redirect)).isEqualTo(PAGE);

        assertThat(project.getVisibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);
        verify(projects, never()).save(any());
    }

    @Test
    void anotherStudentsProjectIsNotFound() {
        User other = user("u-other", "diger@stu.adu.edu.tr", UserRole.STUDENT);
        when(users.findByEmailIgnoreCase("diger@stu.adu.edu.tr")).thenReturn(Optional.of(other));
        when(projects.findByProjectIdAndOwner("p1", other)).thenReturn(Optional.empty());
        VisibilityForm form = new VisibilityForm(VisibilityLevel.APPROVAL_REQUIRED);

        assertThatThrownBy(() -> controller.save("p1", form, errors(form), () -> "diger@stu.adu.edu.tr", model, redirect))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(projects, never()).save(any());
    }

    @Test
    void advisorCannotSetAVisibilityLevel() {
        User advisor = user("u-advisor", "danisman@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        when(users.findByEmailIgnoreCase("danisman@adu.edu.tr")).thenReturn(Optional.of(advisor));

        assertThatThrownBy(() -> controller.form("p1", () -> "danisman@adu.edu.tr", model))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void visitorAndUnknownAccountAreRefused() {
        when(users.findByEmailIgnoreCase("silinmis@stu.adu.edu.tr")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.form("p1", null, model))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> controller.form("p1", () -> "silinmis@stu.adu.edu.tr", model))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private void signedInOwnerWithProject() {
        when(users.findByEmailIgnoreCase("sahip@stu.adu.edu.tr")).thenReturn(Optional.of(owner));
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.of(project));
    }

    private Project project() {
        Project project = new Project();
        ReflectionTestUtils.setField(project, "projectId", "p1");
        project.setOwner(owner);
        project.setVisibilitySetting(new VisibilitySetting(VisibilityLevel.PUBLIC));
        return project;
    }

    /** The form is a record, so its value is read from the field (as Spring does for records). */
    private static BindingResult errors(VisibilityForm form) {
        return new DirectFieldBindingResult(form, "form");
    }

    private static User user(String id, String email, UserRole role) {
        User user = new User("Test " + id, email, role);
        ReflectionTestUtils.setField(user, "userId", id);
        user.setVerified(true);
        return user;
    }
}
