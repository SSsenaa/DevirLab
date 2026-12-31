package com.devirlab.resource;

import com.devirlab.domain.ExternalResource;
import com.devirlab.domain.Project;
import com.devirlab.domain.ResourceType;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ConcurrentModel;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.security.Principal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** US-13 (add) and US-14 (edit, remove) without a database: the repositories are Mockito test doubles. */
@ExtendWith(MockitoExtension.class)
class ResourceControllerUnitTest {

    private static final String LIST = "redirect:/my-projects/{id}/resources";
    private static final String PAGE = "resources/list";

    @Mock ProjectRepository projects;
    @Mock UserRepository users;
    @InjectMocks ResourceController controller;

    private final Principal principal = () -> "owner@stu.adu.edu.tr";
    private final User owner = new User("Owner", "owner@stu.adu.edu.tr", UserRole.STUDENT);
    private final Project project = new Project();
    private final RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

    @BeforeEach
    void signedInOwner() {
        when(users.findByEmailIgnoreCase("owner@stu.adu.edu.tr")).thenReturn(Optional.of(owner));
        project.setOwner(owner);
        resource("r1", "https://example.com/1");
        resource("r2", "https://example.com/2");
    }

    private void resource(String id, String url) {
        ExternalResource resource = new ExternalResource(project, "Kaynak " + id, url, ResourceType.DEMO);
        ReflectionTestUtils.setField(resource, "resourceId", id);
        project.getExternalResources().add(resource);
    }

    private void ownsTheProject() {
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.of(project));
    }

    private String add(String url) {
        ResourceForm form = new ResourceForm("Yeni", url, ResourceType.OTHER);
        return controller.add("p1", form, new BeanPropertyBindingResult(form, "form"), principal,
                new ConcurrentModel(), redirect);
    }

    private String update(String resourceId, ResourceForm form) {
        return controller.update("p1", resourceId, form, new BeanPropertyBindingResult(form, "form"), principal,
                new ConcurrentModel(), redirect);
    }

    @Test
    void newAddressIsAdded() {
        ownsTheProject();
        assertThat(add("https://example.com/3")).isEqualTo(LIST);
        assertThat(project.getExternalResources()).hasSize(3);
        assertThat(project.getUpdatedDate()).isNotNull();
        verify(projects).save(project);
    }

    @Test
    void sameOrInvalidAddressIsNotAdded() {
        ownsTheProject();
        assertThat(add("https://example.com/1")).isEqualTo(PAGE);
        assertThat(add("example.com")).isEqualTo(PAGE);
        assertThat(project.getExternalResources()).hasSize(2);
        verify(projects, never()).save(any());
    }

    @Test
    void editMayKeepItsOwnAddressButNotTakeAnother() {
        ownsTheProject();
        assertThat(update("r1", new ResourceForm("Yeni ad", "https://example.com/2", ResourceType.DEMO))).isEqualTo(PAGE);
        verify(projects, never()).save(any());
        assertThat(update("r1", new ResourceForm("Yeni ad", "https://example.com/1", ResourceType.DEMO))).isEqualTo(LIST);
        assertThat(project.getExternalResources().get(0).getTitle()).isEqualTo("Yeni ad");
        verify(projects).save(project);
    }

    @Test
    void savingTheSameValuesWritesNothing() {
        ownsTheProject();
        assertThat(update("r1", ResourceForm.from(project.getExternalResources().get(0)))).isEqualTo(LIST);
        assertThat(redirect.getFlashAttributes().get("noticeKind")).isEqualTo("info");
        verify(projects, never()).save(any());
    }

    @Test
    void removedResourceLeavesTheOthers() {
        ownsTheProject();
        assertThat(controller.remove("p1", "r1", principal, redirect)).isEqualTo(LIST);
        assertThat(project.getExternalResources()).extracting(ExternalResource::getResourceId).containsExactly("r2");
        verify(projects).save(project);
    }

    @Test
    void unknownResourceIsNotFound() {
        ownsTheProject();
        assertThatThrownBy(() -> controller.remove("p1", "missing", principal, redirect))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        verify(projects, never()).save(any());
    }

    @Test
    void onlyTheOwnerReachesTheResources() {
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.remove("p1", "r1", principal, redirect))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        owner.setRole(UserRole.ACADEMIC_ADVISOR);
        assertThatThrownBy(() -> add("https://example.com/3"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThat(project.getExternalResources()).hasSize(2);
    }
}
