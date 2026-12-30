package com.devirlab.project;

import com.devirlab.access.AccessControlService;
import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.Project;
import com.devirlab.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** US-08: who receives a cover image, with test doubles for the database, the access rules and the files. */
@ExtendWith(MockitoExtension.class)
class CoverImageControllerUnitTest {

    @Mock ProjectRepository projects;
    @Mock AccessControlService accessControl;
    @Mock CurrentUserService currentUser;
    @Mock CoverImageStorage covers;
    @InjectMocks CoverImageController controller;

    private final Project project = new Project();

    private void projectWithCover(String name, boolean visible) {
        when(projects.findByCoverImageUrl("/covers/" + name)).thenReturn(Optional.of(project));
        when(accessControl.canSee(null, project)).thenReturn(visible);
    }

    @ParameterizedTest
    @CsvSource({"a.png, image/png", "a.jpg, image/jpeg"})
    void visibleCoverIsSentWithItsType(String name, String type) {
        projectWithCover(name, true);
        when(covers.load(name)).thenReturn(new ByteArrayResource(new byte[]{1}));

        assertThat(controller.cover(name).getHeaders().getContentType()).hasToString(type);
    }

    @Test
    void coverOfAHiddenProjectIsNotFoundAndNotRead() {
        projectWithCover("a.png", false);
        assertThatThrownBy(() -> controller.cover("a.png"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        verify(covers, never()).load(any());
    }

    @Test
    void missingFileIsNotFound() {
        projectWithCover("a.png", true);
        when(covers.load("a.png")).thenReturn(new FileSystemResource("no-such-folder/a.png"));
        assertThatThrownBy(() -> controller.cover("a.png"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
    }
}
