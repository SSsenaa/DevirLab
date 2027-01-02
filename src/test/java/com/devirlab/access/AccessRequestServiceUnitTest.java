package com.devirlab.access;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.AccessRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * US-21 sending an access request, US-22 approving or rejecting it, US-23 following its status.
 * Without a database: the access request repository and the access control service are Mockito test doubles.
 */
@ExtendWith(MockitoExtension.class)
class AccessRequestServiceUnitTest {

    @Mock AccessRequestRepository requests;
    @Mock AccessControlService accessControl;
    @InjectMocks AccessRequestService service;

    private final User owner = user("u-owner", "sahip@stu.adu.edu.tr", true);
    private final User student = user("u-student", "ogrenci@stu.adu.edu.tr", true);
    private final Project project = project(VisibilityLevel.APPROVAL_REQUIRED);

    @BeforeEach
    void requestIsPossibleByDefault() {
        lenient().when(accessControl.resolveAccess(student, project)).thenReturn(ProjectAccess.BASIC);
        lenient().when(requests.save(any(AccessRequest.class))).thenAnswer(call -> call.getArgument(0));
    }

    // ---------- US-21 ----------

    @Test
    void requestIsSavedAsPendingWithTheTrimmedMessage() {
        AccessRequest request = service.submit(student, project, "  Bitirme projem için inceleyebilir miyim?  ");

        assertThat(request.getRequester()).isSameAs(student);
        assertThat(request.getProject()).isSameAs(project);
        assertThat(request.getRequestStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(request.getRequestMessage()).isEqualTo("Bitirme projem için inceleyebilir miyim?");
        verify(requests).save(request);
    }

    @Test
    void messageIsOptional() {
        assertThat(service.submit(student, project, "   ").getRequestMessage()).isNull();
        assertThat(service.submit(student, project, null).getRequestMessage()).isNull();
    }

    @Test
    void messageOf1000CharactersIsAcceptedAnd1001AreRefused() {
        assertThat(service.submit(student, project, "a".repeat(1000)).getRequestMessage()).hasSize(1000);

        assertThatThrownBy(() -> service.submit(student, project, "a".repeat(1001)))
                .isInstanceOf(AccessRequestException.class)
                .hasMessage("İstek mesajı en fazla 1000 karakter olabilir.");
    }

    @Test
    void unverifiedOrSignedOutUserCannotSendARequest() {
        User unverified = user("u-new", "yeni@stu.adu.edu.tr", false);
        String expected = "Erişim isteği göndermek için doğrulanmış bir hesapla giriş yapmalısın.";

        assertRefused(unverified, project, expected);
        assertRefused(null, project, expected);
    }

    @Test
    void requestIsPossibleOnlyForProjectsThatNeedApproval() {
        assertRefused(student, project(VisibilityLevel.PUBLIC), "Bu proje için erişim isteği gönderilemez.");
        assertRefused(student, project(VisibilityLevel.ADU_TEAM_ONLY), "Bu proje için erişim isteği gönderilemez.");
        assertRefused(student, null, "Proje bulunamadı.");
    }

    @Test
    void ownerCannotRequestTheOwnProject() {
        assertRefused(owner, project, "Kendi projen için erişim isteği gönderemezsin.");
    }

    @Test
    void userWithFullAccessCannotSendARequest() {
        when(accessControl.resolveAccess(student, project)).thenReturn(ProjectAccess.FULL);

        assertRefused(student, project, "Bu projeye zaten tam erişimin var.");
    }

    @Test
    void secondPendingRequestForTheSameProjectIsRefused() {
        when(requests.existsByRequesterAndProjectAndRequestStatus(student, project, RequestStatus.PENDING)).thenReturn(true);

        assertRefused(student, project, "Bu proje için beklemede olan bir isteğin zaten var.");
    }

    // ---------- US-22 ----------

    @Test
    void ownerApprovesARequest() {
        AccessRequest request = pendingRequest("r1");
        LocalDateTime before = LocalDateTime.now();

        service.approve(owner, "r1");

        assertThat(request.getRequestStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(request.getEvaluator()).isSameAs(owner);
        assertThat(request.getResponseDate()).isBetween(before, LocalDateTime.now());
        verify(requests).save(request);
    }

    @Test
    void ownerRejectsARequest() {
        AccessRequest request = pendingRequest("r1");

        service.reject(owner, "r1");

        assertThat(request.getRequestStatus()).isEqualTo(RequestStatus.REJECTED);
        assertThat(request.getEvaluator()).isSameAs(owner);
        verify(requests).save(request);
    }

    @Test
    void onlyTheOwnerCanEvaluateARequest() {
        AccessRequest request = pendingRequest("r1");

        assertThatThrownBy(() -> service.approve(student, "r1"))
                .isInstanceOf(AccessRequestException.class)
                .hasMessage("Bu isteği yalnızca proje sahibi değerlendirebilir.");
        assertThatThrownBy(() -> service.reject(null, "r1"))
                .isInstanceOf(AccessRequestException.class)
                .hasMessage("Bu isteği yalnızca proje sahibi değerlendirebilir.");
        assertThat(request.getRequestStatus()).isEqualTo(RequestStatus.PENDING);
        verify(requests, never()).save(any());
    }

    @Test
    void evaluatedRequestCannotBeEvaluatedAgain() {
        AccessRequest request = pendingRequest("r1");
        request.setRequestStatus(RequestStatus.REJECTED);

        assertThatThrownBy(() -> service.approve(owner, "r1"))
                .isInstanceOf(AccessRequestException.class)
                .hasMessage("Bu istek zaten değerlendirilmiş.");
        assertThat(request.getRequestStatus()).isEqualTo(RequestStatus.REJECTED);
        verify(requests, never()).save(any());
    }

    @Test
    void unknownRequestIsNotFound() {
        when(requests.findById("yok")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(owner, "yok")).hasMessage("Erişim isteği bulunamadı.");
        assertThatThrownBy(() -> service.reject(owner, null)).hasMessage("Erişim isteği bulunamadı.");
    }

    @Test
    void ownerSeesOnlyThePendingRequestsOldestFirst() {
        List<AccessRequest> waiting = List.of(new AccessRequest(student, project, null));
        when(requests.findByProjectOwnerAndRequestStatusOrderByRequestDateAsc(owner, RequestStatus.PENDING)).thenReturn(waiting);

        assertThat(service.incomingRequests(owner)).isSameAs(waiting);
        assertThat(service.incomingRequests(null)).isEmpty();
    }

    // ---------- US-23 ----------

    @Test
    void studentSeesTheSentRequestsWithTheirStatusNewestFirst() {
        AccessRequest approved = new AccessRequest(student, project, null);
        approved.setRequestStatus(RequestStatus.APPROVED);
        AccessRequest pending = new AccessRequest(student, project(VisibilityLevel.APPROVAL_REQUIRED), null);
        when(requests.findByRequesterOrderByRequestDateDesc(student)).thenReturn(List.of(pending, approved));

        assertThat(service.sentRequests(student)).extracting(AccessRequest::getRequestStatus)
                .containsExactly(RequestStatus.PENDING, RequestStatus.APPROVED);
    }

    @Test
    void visitorHasNoSentRequests() {
        assertThat(service.sentRequests(null)).isEmpty();
        assertThat(service.hasPendingRequest(null, project)).isFalse();
        verifyNoInteractions(requests);
    }

    private void assertRefused(User requester, Project target, String reason) {
        assertThat(service.reasonRequestNotPossible(requester, target)).isEqualTo(reason);
        assertThatThrownBy(() -> service.submit(requester, target, "Lütfen"))
                .isInstanceOf(AccessRequestException.class)
                .hasMessage(reason);
        verify(requests, never()).save(any());
    }

    private AccessRequest pendingRequest(String id) {
        AccessRequest request = new AccessRequest(student, project, "Lütfen");
        ReflectionTestUtils.setField(request, "requestId", id);
        when(requests.findById(id)).thenReturn(Optional.of(request));
        return request;
    }

    private Project project(VisibilityLevel level) {
        Project project = new Project();
        ReflectionTestUtils.setField(project, "projectId", "p-" + level + "-" + System.nanoTime());
        project.setOwner(owner);
        project.setVisibilitySetting(new VisibilitySetting(level));
        return project;
    }

    private static User user(String id, String email, boolean verified) {
        User user = new User("Test " + id, email, UserRole.STUDENT);
        ReflectionTestUtils.setField(user, "userId", id);
        user.setVerified(verified);
        return user;
    }
}
