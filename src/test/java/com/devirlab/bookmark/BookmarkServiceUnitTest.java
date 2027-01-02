package com.devirlab.bookmark;

import com.devirlab.access.AccessControlService;
import com.devirlab.domain.Bookmark;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.BookmarkRepository;
import com.devirlab.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * US-27 saving a project, US-28 the list of saved projects and removing one.
 * Without a database: the bookmark and project repositories and the access control service are Mockito test doubles.
 */
@ExtendWith(MockitoExtension.class)
class BookmarkServiceUnitTest {

    @Mock BookmarkRepository bookmarks;
    @Mock ProjectRepository projects;
    @Mock AccessControlService accessControl;
    @InjectMocks BookmarkService service;

    private final User student = user("u-student", UserRole.STUDENT);
    private final Project project = project("p1", "Akıllı Kampüs");

    // ---------- US-27 ----------

    @Test
    void visibleProjectIsSavedOnce() {
        when(projects.findById("p1")).thenReturn(Optional.of(project));
        when(accessControl.canSee(student, project)).thenReturn(true);
        when(bookmarks.existsByUserAndProject(student, project)).thenReturn(false, true);

        assertThat(service.save(student, "p1")).isTrue();
        assertThat(service.save(student, "p1")).isFalse();

        verify(bookmarks).saveAndFlush(any(Bookmark.class));
    }

    @Test
    void savedBookmarkBelongsToTheStudentAndTheProject() {
        when(projects.findById("p1")).thenReturn(Optional.of(project));
        when(accessControl.canSee(student, project)).thenReturn(true);

        service.save(student, "p1");

        verify(bookmarks).saveAndFlush(argThat(bookmark ->
                bookmark.getUser() == student && bookmark.getProject() == project));
    }

    @Test
    void hiddenProjectAnswersLikeAnUnknownOne() {
        when(projects.findById("p1")).thenReturn(Optional.of(project));
        when(accessControl.canSee(student, project)).thenReturn(false);
        when(projects.findById("yok")).thenReturn(Optional.empty());

        assertStatus(() -> service.save(student, "p1"), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.save(student, "yok"), HttpStatus.NOT_FOUND);
        verifyNoInteractions(bookmarks);
    }

    @Test
    void advisorCannotSaveProjects() {
        assertStatus(() -> service.save(user("u-advisor", UserRole.ACADEMIC_ADVISOR), "p1"), HttpStatus.FORBIDDEN);
        verifyNoInteractions(projects, bookmarks);
    }

    // ---------- US-28 ----------

    @Test
    void listLeavesOutProjectsThatAreNoLongerVisible() {
        Project hidden = project("p2", "Gizli Proje");
        Bookmark visible = bookmark("b1", student, project);
        Bookmark nowHidden = bookmark("b2", student, hidden);
        when(bookmarks.findByUserOrderBySavedDateDesc(student)).thenReturn(List.of(nowHidden, visible));
        when(accessControl.canSee(student, project)).thenReturn(true);
        when(accessControl.canSee(student, hidden)).thenReturn(false);

        assertThat(service.savedBookmarks(student)).containsExactly(visible);
    }

    @Test
    void visitorHasNoSavedProjects() {
        assertThat(service.savedBookmarks(null)).isEmpty();
        assertThat(service.savedProjectIds(null)).isEmpty();
        verifyNoInteractions(bookmarks);
    }

    @Test
    void savedProjectIdsComeFromTheRepository() {
        when(bookmarks.findProjectIdsByUser(student)).thenReturn(Set.of("p1"));

        assertThat(service.savedProjectIds(student)).containsExactly("p1");
    }

    @Test
    void studentRemovesOwnBookmarkAndGetsTheProjectTitle() {
        Bookmark own = bookmark("b1", student, project);
        when(bookmarks.findById("b1")).thenReturn(Optional.of(own));

        assertThat(service.remove(student, "b1")).isEqualTo("Akıllı Kampüs");

        var order = inOrder(bookmarks);
        order.verify(bookmarks).delete(own);
        order.verify(bookmarks).flush();
    }

    @Test
    void someoneElsesOrAnUnknownBookmarkIsNotFound() {
        User other = user("u-other", UserRole.STUDENT);
        when(bookmarks.findById("b1")).thenReturn(Optional.of(bookmark("b1", other, project)));
        when(bookmarks.findById("yok")).thenReturn(Optional.empty());

        assertStatus(() -> service.remove(student, "b1"), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.remove(null, "b1"), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.remove(student, "yok"), HttpStatus.NOT_FOUND);
        verify(bookmarks, never()).delete(any());
    }

    private static void assertStatus(Runnable call, HttpStatus status) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(status));
    }

    private static Bookmark bookmark(String id, User user, Project project) {
        Bookmark bookmark = new Bookmark(user, project);
        ReflectionTestUtils.setField(bookmark, "bookmarkId", id);
        return bookmark;
    }

    private static Project project(String id, String title) {
        Project project = new Project();
        ReflectionTestUtils.setField(project, "projectId", id);
        project.setTitle(title);
        return project;
    }

    private static User user(String id, UserRole role) {
        User user = new User("Test " + id, id + "@stu.adu.edu.tr", role);
        ReflectionTestUtils.setField(user, "userId", id);
        user.setVerified(true);
        return user;
    }
}
