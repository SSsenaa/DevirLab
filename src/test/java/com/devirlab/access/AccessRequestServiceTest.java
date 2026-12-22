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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-21 acceptance criteria: sending an access request. */
@SpringBootTest
@Transactional
@Import(AccessTestFixture.class)
class AccessRequestServiceTest {

    @Autowired
    private AccessRequestService accessRequestService;

    @Autowired
    private AccessRequestRepository accessRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessTestFixture data;

    /** Requests that exist before each test (the shared test database may already hold some). */
    private long existing;

    @BeforeEach
    void setUp() {
        data.create();
        existing = accessRequestRepository.count();
    }

    private long newRequests() {
        return accessRequestRepository.count() - existing;
    }

    // ----- a request belongs to one project and starts as PENDING -----

    @Test
    void studentSendsRequestThatStartsAsPending() {
        AccessRequest request = accessRequestService.submit(
                data.verifiedStudent, data.approvalRequiredProject, "Bitirme projem için incelemek istiyorum.");

        AccessRequest saved = accessRequestRepository.findById(request.getRequestId()).orElseThrow();
        assertThat(saved.getRequestStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(saved.getRequester()).isEqualTo(data.verifiedStudent);
        assertThat(saved.getProject().getProjectId()).isEqualTo(data.approvalRequiredProject.getProjectId());
        assertThat(saved.getRequestMessage()).isEqualTo("Bitirme projem için incelemek istiyorum.");
        assertThat(saved.getRequestDate()).isNotNull();
        assertThat(saved.getEvaluator()).isNull();
        assertThat(saved.getResponseDate()).isNull();
    }

    // ----- the message is optional -----

    @Test
    void messageIsOptional() {
        AccessRequest withoutMessage = accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, null);
        assertThat(withoutMessage.getRequestMessage()).isNull();
    }

    @Test
    void blankMessageIsStoredAsNoMessage() {
        AccessRequest request = accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, "   ");
        assertThat(request.getRequestMessage()).isNull();
    }

    @Test
    void messageLongerThanTheLimitIsRejected() {
        String tooLong = "a".repeat(AccessRequestService.MAX_MESSAGE_LENGTH + 1);

        assertThatThrownBy(() -> accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, tooLong))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("en fazla");
        assertThat(newRequests()).isZero();
    }

    // ----- a second pending request for the same project cannot be sent -----

    @Test
    void secondPendingRequestForTheSameProjectIsRejected() {
        accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, "İlk istek");

        assertThatThrownBy(() -> accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, "İkinci istek"))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("beklemede");
        assertThat(newRequests()).isEqualTo(1);
    }

    @Test
    void newRequestIsPossibleAfterARejectedOne() {
        data.accessRequest(data.verifiedStudent, data.approvalRequiredProject, RequestStatus.REJECTED);

        AccessRequest request = accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, null);

        assertThat(request.getRequestStatus()).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void otherStudentsCanRequestTheSameProject() {
        User anotherStudent = new User("Another Student", "another@stu.adu.edu.tr", UserRole.STUDENT);
        anotherStudent.setPasswordHash("not-used-in-these-tests");
        anotherStudent.setVerified(true);
        anotherStudent = userRepository.save(anotherStudent);

        accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, null);
        accessRequestService.submit(anotherStudent, data.approvalRequiredProject, null);

        assertThat(newRequests()).isEqualTo(2);
    }

    // ----- who can send a request, and for which project -----

    @Test
    void requestIsOnlyForApprovalRequiredProjects() {
        assertThatThrownBy(() -> accessRequestService.submit(data.verifiedStudent, data.publicProject, null))
                .isInstanceOf(AccessRequestException.class);
        assertThatThrownBy(() -> accessRequestService.submit(data.verifiedStudent, data.aduTeamOnlyProject, null))
                .isInstanceOf(AccessRequestException.class);
        assertThat(newRequests()).isZero();
    }

    @Test
    void ownerCannotRequestOwnProject() {
        data.owner.setVerified(true);

        assertThatThrownBy(() -> accessRequestService.submit(data.owner, data.approvalRequiredProject, null))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("Kendi projen");
    }

    @Test
    void userWithFullAccessCannotRequest() {
        // a team member already reads the team's projects in full
        assertThatThrownBy(() -> accessRequestService.submit(data.teamMember, data.approvalRequiredProject, null))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("zaten tam erişimin");

        // so does a student whose earlier request was approved
        data.accessRequest(data.verifiedStudent, data.approvalRequiredProject, RequestStatus.APPROVED);
        assertThatThrownBy(() -> accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, null))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("zaten tam erişimin");
    }

    @Test
    void visitorsAndUnverifiedUsersCannotRequest() {
        assertThatThrownBy(() -> accessRequestService.submit(null, data.approvalRequiredProject, null))
                .isInstanceOf(AccessRequestException.class);
        assertThatThrownBy(() -> accessRequestService.submit(data.unverifiedStudent, data.approvalRequiredProject, null))
                .isInstanceOf(AccessRequestException.class);
        assertThat(newRequests()).isZero();
    }

    @Test
    void academicAdvisorsRequestAccessOnlyForProjectsTheyDoNotAdvise() {
        User advisor = new User("Test Advisor", "advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        advisor.setPasswordHash("not-used-in-these-tests");
        advisor.setVerified(true);
        User savedAdvisor = userRepository.save(advisor);

        assertThat(accessRequestService.submit(savedAdvisor, data.approvalRequiredProject, null).getRequestStatus())
                .isEqualTo(RequestStatus.PENDING);

        data.approvalRequiredProject.setAdvisor(savedAdvisor);
        assertThatThrownBy(() -> accessRequestService.submit(savedAdvisor, data.approvalRequiredProject, null))
                .isInstanceOf(AccessRequestException.class)
                .hasMessageContaining("zaten tam erişimin var");
    }

    @Test
    void missingProjectIsRejected() {
        assertThatThrownBy(() -> accessRequestService.submit(data.verifiedStudent, null, null))
                .isInstanceOf(AccessRequestException.class);
    }

    // ----- pending check used by the page (part 2) -----

    @Test
    void pendingRequestIsReported() {
        assertThat(accessRequestService.hasPendingRequest(data.verifiedStudent, data.approvalRequiredProject)).isFalse();

        accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, null);

        assertThat(accessRequestService.hasPendingRequest(data.verifiedStudent, data.approvalRequiredProject)).isTrue();
    }
}
