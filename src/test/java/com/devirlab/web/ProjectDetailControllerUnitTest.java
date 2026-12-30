package com.devirlab.web;

import com.devirlab.access.AccessControlService;
import com.devirlab.access.ProjectAccess;
import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** US-24, without a database. */
@ExtendWith(MockitoExtension.class)
class ProjectDetailControllerUnitTest {

    @Mock ProjectRepository projects;
    @Mock AccessControlService accessControl;
    @Mock CurrentUserService currentUser;
    @InjectMocks ProjectDetailController controller;

    private Project project() {
        Project project = new Project();
        project.setTitle("Sera");
        project.setSummary("Özet metni");
        project.setStartDate(LocalDate.of(2026, 10, 1));
        project.setOwner(new User("Owner", "owner@stu.adu.edu.tr", UserRole.STUDENT));
        project.setAcademicUnit(new AcademicUnit("Mühendislik Fakültesi"));
        project.setCategory(new Category("Bitirme Projesi"));
        return project;
    }

    private GalleryCard open(ProjectAccess access) {
        Project project = project();
        when(projects.findById("p1")).thenReturn(Optional.of(project));
        when(currentUser.getCurrentUser()).thenReturn(Optional.empty());
        when(accessControl.resolveAccess(null, project)).thenReturn(access);
        ConcurrentModel model = new ConcurrentModel();
        controller.detail("p1", model);
        return (GalleryCard) model.getAttribute("card");
    }

    @Test
    void fullAccessShowsTheSummary() {
        GalleryCard card = open(ProjectAccess.FULL);

        assertThat(card.locked()).isFalse();
        assertThat(card.summary()).isEqualTo("Özet metni");
    }

    @Test
    void basicAccessHidesTheSummary() {
        GalleryCard card = open(ProjectAccess.BASIC);

        assertThat(card.locked()).isTrue();
        assertThat(card.summary()).isEmpty();
    }

    @Test
    void noAccessLooksLikeAMissingProject() {
        assertThatThrownBy(() -> open(ProjectAccess.NONE))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }

    @Test
    void unknownProjectIsNotFound() {
        when(projects.findById("yok")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.detail("yok", new ConcurrentModel()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }
}
