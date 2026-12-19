package com.devirlab.access;

import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.repository.ProjectRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * US-21: the page where a student asks for access to a project that shows only basic information.
 * It is opened from the locked project's details on the home gallery.
 */
@Controller
public class AccessRequestController {

    private final AccessRequestService accessRequestService;
    private final AccessControlService accessControlService;
    private final ProjectRepository projectRepository;
    private final CurrentUserService currentUserService;

    public AccessRequestController(AccessRequestService accessRequestService,
                                   AccessControlService accessControlService,
                                   ProjectRepository projectRepository,
                                   CurrentUserService currentUserService) {
        this.accessRequestService = accessRequestService;
        this.accessControlService = accessControlService;
        this.projectRepository = projectRepository;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/projects/{id}/access-request")
    @Transactional(readOnly = true)
    public String showRequestForm(@PathVariable String id, Model model) {
        User viewer = currentUserService.requireCurrentUser();
        Project project = visibleProject(id, viewer);
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new AccessRequestForm());
        }
        addPageState(model, viewer, project);
        return "access/request";
    }

    @PostMapping("/projects/{id}/access-request")
    @Transactional
    public String sendRequest(@PathVariable String id,
                              @Valid @ModelAttribute("form") AccessRequestForm form,
                              BindingResult bindingResult,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        User viewer = currentUserService.requireCurrentUser();
        Project project = visibleProject(id, viewer);
        if (bindingResult.hasErrors()) {
            addPageState(model, viewer, project);
            return "access/request";
        }
        try {
            accessRequestService.submit(viewer, project, form.getRequestMessage());
        } catch (AccessRequestException e) {
            model.addAttribute("error", e.getMessage());
            addPageState(model, viewer, project);
            return "access/request";
        }
        redirectAttributes.addFlashAttribute("notice",
                "Erişim isteğin gönderildi. Proje sahibi yanıtlayana kadar isteğin beklemede kalır.");
        // redirect after POST: refreshing the page does not send the request again
        return "redirect:/projects/" + project.getProjectId() + "/access-request";
    }

    /** The project, or 404 when it does not exist or is hidden from the viewer (US-20: NONE). */
    private Project visibleProject(String id, User viewer) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (accessControlService.resolveAccess(viewer, project) == ProjectAccess.NONE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return project;
    }

    private void addPageState(Model model, User viewer, Project project) {
        model.addAttribute("project", project);
        model.addAttribute("pending", accessRequestService.hasPendingRequest(viewer, project));
        model.addAttribute("reason", accessRequestService.reasonRequestNotPossible(viewer, project));
        model.addAttribute("maxLength", AccessRequestService.MAX_MESSAGE_LENGTH);
    }
}
