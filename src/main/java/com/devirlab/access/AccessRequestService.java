package com.devirlab.access;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AccessRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * US-21: a student sends an access request for a restricted project.
 * An academic advisor does the same for restricted projects they do not advise (US-12).
 * US-22: the project owner approves or rejects the incoming requests.
 * US-23: a student sees the status of the requests they sent.
 *
 * <ul>
 *   <li>A request belongs to exactly one project and starts as PENDING.</li>
 *   <li>The request message is optional.</li>
 *   <li>A second pending request for the same project cannot be sent.</li>
 * </ul>
 *
 * Requests are possible only for APPROVAL_REQUIRED projects: they are the projects that show basic information
 * until access is approved (US-20). An approved request opens the project through {@link AccessControlService}.
 */
@Service
@Transactional
public class AccessRequestService {

    /** Same limit as the request_message column of AccessRequest. */
    public static final int MAX_MESSAGE_LENGTH = 1000;

    private final AccessRequestRepository accessRequestRepository;
    private final AccessControlService accessControlService;

    public AccessRequestService(AccessRequestRepository accessRequestRepository,
                                AccessControlService accessControlService) {
        this.accessRequestRepository = accessRequestRepository;
        this.accessControlService = accessControlService;
    }

    /**
     * Saves a new PENDING request of the requester for the project.
     *
     * @throws AccessRequestException when one of the request rules is broken (the message explains which)
     */
    public AccessRequest submit(User requester, Project project, String requestMessage) {
        String reason = reasonRequestNotPossible(requester, project);
        if (reason != null) {
            throw new AccessRequestException(reason);
        }

        String message = normalizeMessage(requestMessage);
        if (message != null && message.length() > MAX_MESSAGE_LENGTH) {
            throw new AccessRequestException("İstek mesajı en fazla " + MAX_MESSAGE_LENGTH + " karakter olabilir.");
        }

        return accessRequestRepository.save(new AccessRequest(requester, project, message));
    }

    /**
     * Why the requester cannot send a request for the project, or null when a request is possible.
     * The request page uses it to show the reason instead of the form.
     */
    @Transactional(readOnly = true)
    public String reasonRequestNotPossible(User requester, Project project) {
        if (requester == null || !requester.isVerified()) {
            return "Erişim isteği göndermek için doğrulanmış bir hesapla giriş yapmalısın.";
        }
        if (project == null) {
            return "Proje bulunamadı.";
        }
        if (project.getVisibilityLevel() != VisibilityLevel.APPROVAL_REQUIRED) {
            return "Bu proje için erişim isteği gönderilemez.";
        }
        if (project.isOwnedBy(requester)) {
            return "Kendi projen için erişim isteği gönderemezsin.";
        }
        if (accessControlService.resolveAccess(requester, project) == ProjectAccess.FULL) {
            return "Bu projeye zaten tam erişimin var.";
        }
        if (hasPendingRequest(requester, project)) {
            return "Bu proje için beklemede olan bir isteğin zaten var.";
        }
        return null;
    }

    // ---------- US-22: the project owner approves or rejects incoming requests ----------

    /** The pending requests for the owner's projects, oldest first (the one waiting longest on top). */
    @Transactional(readOnly = true)
    public List<AccessRequest> incomingRequests(User owner) {
        if (owner == null) {
            return List.of();
        }
        return accessRequestRepository.findByProjectOwnerAndRequestStatusOrderByRequestDateAsc(
                owner, RequestStatus.PENDING);
    }

    /** The owner approves the request: the project opens in full for the requester (US-20). */
    public AccessRequest approve(User owner, String requestId) {
        return evaluate(owner, requestId, RequestStatus.APPROVED);
    }

    /** The owner rejects the request: the project keeps showing only basic information. */
    public AccessRequest reject(User owner, String requestId) {
        return evaluate(owner, requestId, RequestStatus.REJECTED);
    }

    /**
     * Only the project owner evaluates a request. The status becomes APPROVED or REJECTED,
     * and the evaluator and responseDate are saved. An evaluated request cannot be evaluated again.
     */
    private AccessRequest evaluate(User owner, String requestId, RequestStatus decision) {
        AccessRequest request = (requestId == null ? Optional.<AccessRequest>empty()
                : accessRequestRepository.findById(requestId))
                .orElseThrow(() -> new AccessRequestException("Erişim isteği bulunamadı."));
        if (owner == null || !request.getProject().isOwnedBy(owner)) {
            throw new AccessRequestException("Bu isteği yalnızca proje sahibi değerlendirebilir.");
        }
        if (request.getRequestStatus() != RequestStatus.PENDING) {
            throw new AccessRequestException("Bu istek zaten değerlendirilmiş.");
        }
        request.setRequestStatus(decision);
        request.setEvaluator(owner);
        request.setResponseDate(LocalDateTime.now());
        return accessRequestRepository.save(request);
    }

    // ---------- US-23: a student follows the status of the requests they sent ----------

    /** Every request the user sent, with its status (PENDING, APPROVED, REJECTED), newest first. */
    @Transactional(readOnly = true)
    public List<AccessRequest> sentRequests(User requester) {
        if (requester == null) {
            return List.of();
        }
        return accessRequestRepository.findByRequesterOrderByRequestDateDesc(requester);
    }

    /** True when the requester already waits for an answer for this project. */
    @Transactional(readOnly = true)
    public boolean hasPendingRequest(User requester, Project project) {
        return requester != null && project != null
                && accessRequestRepository.existsByRequesterAndProjectAndRequestStatus(
                        requester, project, RequestStatus.PENDING);
    }

    /** The message is optional: blank text is stored as no message. */
    private static String normalizeMessage(String requestMessage) {
        if (requestMessage == null) {
            return null;
        }
        String trimmed = requestMessage.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
