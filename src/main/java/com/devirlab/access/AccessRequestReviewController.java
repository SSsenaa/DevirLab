package com.devirlab.access;

import com.devirlab.auth.CurrentUserService;
import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * US-22: the project owner's page of incoming access requests, with "Onayla" and "Reddet" for each one.
 * Only the project owner can evaluate a request (checked in {@link AccessRequestService}).
 * US-23: the same page shows the requests the user sent and their status.
 */
@Controller
public class AccessRequestReviewController {

    static final String INCOMING_PAGE = "/access-requests/incoming";

    private final AccessRequestService accessRequestService;
    private final CurrentUserService currentUserService;

    public AccessRequestReviewController(AccessRequestService accessRequestService,
                                         CurrentUserService currentUserService) {
        this.accessRequestService = accessRequestService;
        this.currentUserService = currentUserService;
    }

    @GetMapping(INCOMING_PAGE)
    public String incomingRequests(Model model) {
        User owner = currentUserService.requireCurrentUser();
        model.addAttribute("requests", accessRequestService.incomingRequests(owner));
        // US-23: the same page lists the requests this user sent, with their status
        model.addAttribute("sentRequests", accessRequestService.sentRequests(owner));
        return "access/incoming";
    }

    @PostMapping("/access-requests/{id}/approve")
    public String approve(@PathVariable String id, RedirectAttributes redirectAttributes) {
        User owner = currentUserService.requireCurrentUser();
        try {
            AccessRequest request = accessRequestService.approve(owner, id);
            redirectAttributes.addFlashAttribute("notice", "İstek onaylandı. \"" + request.getProject().getTitle()
                    + "\" artık " + request.getRequester().getFullName() + " için tamamen açık.");
        } catch (AccessRequestException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + INCOMING_PAGE;
    }

    @PostMapping("/access-requests/{id}/reject")
    public String reject(@PathVariable String id, RedirectAttributes redirectAttributes) {
        User owner = currentUserService.requireCurrentUser();
        try {
            AccessRequest request = accessRequestService.reject(owner, id);
            redirectAttributes.addFlashAttribute("notice", "İstek reddedildi. \"" + request.getProject().getTitle()
                    + "\" " + request.getRequester().getFullName() + " için kilitli kalacak.");
        } catch (AccessRequestException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + INCOMING_PAGE;
    }
}
