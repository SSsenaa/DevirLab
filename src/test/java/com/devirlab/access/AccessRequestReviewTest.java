package com.devirlab.access;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.AccessRequestRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-22 acceptance criteria: the project owner approves or rejects access requests. */
@SpringBootTest
@Transactional
@Import(AccessTestFixture.class)
class AccessRequestReviewTest {

    @Autowired
    private AccessRequestService accessRequestService;

    @Autowired
    private AccessControlService accessControlService;

    @Autowired
    private AccessRequestRepository accessRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessTestFixture data;

    private AccessRequest request;

    @BeforeEach
    void setUp() {
        data.create();
        request = accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, "İnceleyebilir miyim?");
    }

    private User anotherStudent() {
        User student = new User("Another Student", "another@stu.adu.edu.tr", UserRole.STUDENT);
        student.setPasswordHash("not-used-in-these-tests");
        student.setVerified(true);
        return userRepository.save(student);
    }

    private AccessRequest reloaded(AccessRequest accessRequest) {
        return accessRequestRepository.findById(accessRequest.getRequestId()).orElseThrow();
    }

    // ----- the owner sees the incoming requests -----

    @Test
    void ownerSeesPendingRequestsForOwnProjects() {
        AccessRequest second = accessRequestService.submit(anotherStudent(), data.approvalRequiredProject, null);

        List<AccessRequest> incoming = accessRequestService.incomingRequests(data.owner);

        assertThat(incoming).extracting(AccessRequest::getRequestId)
                .containsExactlyInAnyOrder(request.getRequestId(), second.getRequestId());
    }

    @Test
    void otherUsersDoNotSeeTheOwnersRequests() {
        assertThat(accessRequestService.incomingRequests(data.verifiedStudent)).isEmpty();
        assertThat(accessRequestService.incomingRequests(data.teamMember)).isEmpty();
        assertThat(accessRequestService.incomingRequests(null)).isEmpty();
    }

    // ----- the status becomes APPROVED or REJECTED and responseDate is saved -----

    @Test
    void approvalSavesStatusEvaluatorAndResponseDate() {
        accessRequestService.approve(data.owner, request.getRequestId());

        AccessRequest saved = reloaded(request);
        assertThat(saved.getRequestStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(saved.getEvaluator()).isEqualTo(data.owner);
        assertThat(saved.getResponseDate()).isNotNull();
        assertThat(saved.getResponseDate()).isAfterOrEqualTo(saved.getRequestDate());
    }

    @Test
    void approvalOpensTheProjectForTheRequester() {
        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.approvalRequiredProject))
                .isEqualTo(ProjectAccess.BASIC);

        accessRequestService.approve(data.owner, request.getRequestId());

        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.approvalRequiredProject))
                .isEqualTo(ProjectAccess.FULL);
    }

    @Test
    void rejectionSavesStatusEvaluatorAndResponseDate() {
        accessRequestService.reject(data.owner, request.getRequestId());

        AccessRequest saved = reloaded(request);
        assertThat(saved.getRequestStatus()).isEqualTo(RequestStatus.REJECTED);
        assertThat(saved.getEvaluator()).isEqualTo(data.owner);
        assertThat(saved.getResponseDate()).isNotNull();
    }

    @Test
    void rejectedProjectStaysLocked() {
        accessRequestService.reject(data.owner, request.getRequestId());

        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.approvalRequiredProject))
                .isEqualTo(ProjectAccess.BASIC);
    }

    @Test
    void evaluatedRequestsLeaveTheIncomingList() {
        accessRequestService.approve(data.owner, request.getRequestId());

        assertThat(accessRequestService.incomingRequests(data.owner)).isEmpty();
    }

    // ----- only the project owner evaluates a request -----

    @Test
    void onlyTheProjectOwnerCanEvaluate() {
        // the requester, a team member and an unrelated student cannot decide
        for (User other : List.of(data.verifiedStudent, data.teamMember, anotherStudent())) {
            assertThatThrownBy(() -> accessRequestService.approve(other, request.getRequestId()))
                    .isInstanceOf(AccessRequestException.class)
                    .hasMessageContaining("yalnızca proje sahibi");
            assertThatThrownBy(() -> accessRequestService.reject(other, request.getRequestId()))
                    .isInstanceOf(AccessRequestException.class);
        }
        assertThatThrownBy(() -> accessRequestService.approve(null, request.getRequestId()))
                .isInstanceOf(AccessRequestException.class);

        AccessRequest saved = reloaded(request);
        assertThat(saved.getRequestStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(saved.getEvaluator()).isNull();
        assertThat(saved.getResponseDate()).isNull();
    }

    @Test
    void evaluatedRequestCannotBeEvaluatedAgain() {
        accessRequestService.reject(data.owner, request.getRequestId());

        assertThatThrownBy(() -> accessRequestService.approve(data.owner, request.getRequestId()))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("zaten değerlendirilmiş");
        assertThat(reloaded(request).getRequestStatus()).isEqualTo(RequestStatus.REJECTED);
    }

    @Test
    void unknownRequestIsReported() {
        assertThatThrownBy(() -> accessRequestService.approve(data.owner, "no-such-request"))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("bulunamadı");
        assertThatThrownBy(() -> accessRequestService.reject(data.owner, null))
                .isInstanceOf(AccessRequestException.class);
    }
}
