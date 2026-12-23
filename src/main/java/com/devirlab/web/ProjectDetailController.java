package com.devirlab.web;

import com.devirlab.access.AccessControlService;
import com.devirlab.access.ProjectAccess;
import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.repository.ProjectRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/** TASK-27 (US-24): the detail page of one project, according to the viewer's access (TASK-23). */
@Controller
public class ProjectDetailController {
    private final ProjectRepository projects;
    private final AccessControlService accessControl;
    private final CurrentUserService currentUser;

    public ProjectDetailController(ProjectRepository projects, AccessControlService accessControl,
                                   CurrentUserService currentUser) {
        this.projects = projects;
        this.accessControl = accessControl;
        this.currentUser = currentUser;
    }

    @GetMapping("/projects/{id}")
    @Transactional(readOnly = true)
    public String detail(@PathVariable String id, Model model) {
        Project project = projects.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        User viewer = currentUser.getCurrentUser().orElse(null);
        ProjectAccess access = accessControl.resolveAccess(viewer, project);
        if (access == ProjectAccess.NONE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("card", GalleryCard.fromProject(project, access == ProjectAccess.BASIC));
        model.addAttribute("exampleDetail", false);
        return "projects/detail";
    }
}
