package com.devirlab.project;

import com.devirlab.access.AccessControlService;
import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.repository.ProjectRepository;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/** US-08 (TASK-10): shows an uploaded cover to everyone who may see the project in the gallery (US-20). */
@Controller
public class CoverImageController {

    private final ProjectRepository projects;
    private final AccessControlService accessControl;
    private final CurrentUserService currentUser;
    private final CoverImageStorage covers;

    public CoverImageController(ProjectRepository projects, AccessControlService accessControl,
                                CurrentUserService currentUser, CoverImageStorage covers) {
        this.projects = projects;
        this.accessControl = accessControl;
        this.currentUser = currentUser;
        this.covers = covers;
    }

    @GetMapping(CoverImageStorage.URL_PREFIX + "{name:[0-9a-f-]{36}\\.(?:jpg|png)}")
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> cover(@PathVariable String name) {
        User viewer = currentUser.getCurrentUser().orElse(null);
        Project project = projects.findByCoverImageUrl(CoverImageStorage.URL_PREFIX + name)
                .filter(found -> accessControl.canSee(viewer, found))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Resource image = covers.load(name);
        if (!image.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cover file of " + project.getProjectId());
        }
        return ResponseEntity.ok()
                .contentType(name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                // The browser asks again each time, so a project that was hidden later stays hidden.
                .cacheControl(CacheControl.noCache().cachePrivate())
                .eTag("\"" + name + "\"")
                .body(image);
    }
}
