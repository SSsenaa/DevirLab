package com.devirlab.bookmark;

import com.devirlab.access.AccessControlService;
import com.devirlab.domain.Bookmark;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.BookmarkRepository;
import com.devirlab.repository.ProjectRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

/**
 * US-27: a student saves a project to return to it later.
 * Every project the student can see may be saved, also one that shows only basic information.
 */
@Service
@Transactional
public class BookmarkService {

    private final BookmarkRepository bookmarkRepository;
    private final ProjectRepository projectRepository;
    private final AccessControlService accessControlService;

    public BookmarkService(BookmarkRepository bookmarkRepository, ProjectRepository projectRepository,
                           AccessControlService accessControlService) {
        this.bookmarkRepository = bookmarkRepository;
        this.projectRepository = projectRepository;
        this.accessControlService = accessControlService;
    }

    /**
     * Saves the project for the user (TASK-32). A project that is already saved is not saved again (TASK-33).
     * If two requests arrive at the same moment, the unique constraint refuses the second one with a
     * DataIntegrityViolationException.
     *
     * @return true when a new bookmark was created, false when the project was already saved
     */
    public boolean save(User user, String projectId) {
        if (user.getRole() != UserRole.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        // hidden projects answer like unknown ones, so their existence is not revealed (US-20)
        Project project = projectRepository.findById(projectId)
                .filter(found -> accessControlService.canSee(user, found))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (bookmarkRepository.existsByUserAndProject(user, project)) {
            return false;
        }
        bookmarkRepository.saveAndFlush(new Bookmark(user, project));
        return true;
    }

    /**
     * US-28 (TASK-34): the user's bookmarks, the most recently saved first. A project that the user can no
     * longer see (its visibility changed) is left out, so its title is not revealed (US-20).
     */
    @Transactional(readOnly = true)
    public List<Bookmark> savedBookmarks(User user) {
        if (user == null) {
            return List.of();
        }
        return bookmarkRepository.findByUserOrderBySavedDateDesc(user).stream()
                .filter(bookmark -> accessControlService.canSee(user, bookmark.getProject()))
                .toList();
    }

    /**
     * US-28 (TASK-35): removes one of the user's own bookmarks and returns the title of the project.
     * Someone else's bookmark answers like an unknown one (404), so other users' saved lists are not revealed.
     */
    public String remove(User user, String bookmarkId) {
        Bookmark bookmark = bookmarkRepository.findById(bookmarkId)
                .filter(found -> user != null && found.getUser().equals(user))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String title = bookmark.getProject().getTitle();
        bookmarkRepository.delete(bookmark);
        bookmarkRepository.flush(); // the same project can be saved again right away (unique user + project)
        return title;
    }

    /** Ids of the projects the user has saved; empty for visitors. */
    @Transactional(readOnly = true)
    public Set<String> savedProjectIds(User user) {
        return user == null ? Set.of() : bookmarkRepository.findProjectIdsByUser(user);
    }
}
