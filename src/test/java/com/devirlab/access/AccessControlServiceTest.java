package com.devirlab.access;

import com.devirlab.domain.RequestStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** US-20 acceptance criteria (TASK-23). */
@SpringBootTest
@Transactional
@Import(AccessTestFixture.class)
class AccessControlServiceTest {

    @Autowired
    private AccessControlService accessControlService;

    @Autowired
    private AccessTestFixture data;

    @BeforeEach
    void setUp() {
        data.create();
    }

    // ----- PUBLIC: everyone sees it, visitors only with basic information -----

    @Test
    void everyoneSeesPublicProjects() {
        assertThat(accessControlService.resolveAccess(null, data.publicProject)).isEqualTo(ProjectAccess.BASIC);
        assertThat(accessControlService.resolveAccess(data.unverifiedStudent, data.publicProject)).isEqualTo(ProjectAccess.FULL);
        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.publicProject)).isEqualTo(ProjectAccess.FULL);
    }

    // ----- ADU_TEAM_ONLY: only the members of the project's team (team decision, 14.12.2026) -----

    @Test
    void onlyTeamMembersSeeAduTeamOnlyProjects() {
        assertThat(accessControlService.resolveAccess(data.teamMember, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.FULL);

        // a verified ADÜ student outside the team does not see it at all
        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.NONE);
        assertThat(accessControlService.resolveAccess(null, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.NONE);
        assertThat(accessControlService.resolveAccess(data.unverifiedStudent, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.NONE);
        assertThat(accessControlService.resolveAccess(data.verifiedOutsider, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.NONE);
        assertThat(accessControlService.resolveAccess(data.unverifiedTeamMember, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.NONE);
    }

    @Test
    void aduTeamOnlyProjectWithoutTeamIsVisibleOnlyToItsOwner() {
        data.aduTeamOnlyProject.setTeam(null);

        assertThat(accessControlService.resolveAccess(data.owner, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.FULL);
        assertThat(accessControlService.resolveAccess(data.teamMember, data.aduTeamOnlyProject)).isEqualTo(ProjectAccess.NONE);
    }

    @Test
    void teamMembersReadApprovalRequiredProjectsWithoutARequest() {
        assertThat(accessControlService.resolveAccess(data.teamMember, data.approvalRequiredProject)).isEqualTo(ProjectAccess.FULL);
    }

    // ----- APPROVAL_REQUIRED: basic information until access is approved -----

    @Test
    void approvalRequiredProjectsShowOnlyBasicInformation() {
        assertThat(accessControlService.resolveAccess(null, data.approvalRequiredProject)).isEqualTo(ProjectAccess.BASIC);
        assertThat(accessControlService.resolveAccess(data.unverifiedStudent, data.approvalRequiredProject)).isEqualTo(ProjectAccess.BASIC);
        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.approvalRequiredProject)).isEqualTo(ProjectAccess.BASIC);
    }

    @Test
    void approvedAccessRequestOpensTheFullProject() {
        data.accessRequest(data.verifiedStudent, data.approvalRequiredProject, RequestStatus.APPROVED);

        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.approvalRequiredProject)).isEqualTo(ProjectAccess.FULL);
        // other users are not affected
        assertThat(accessControlService.resolveAccess(data.unverifiedStudent, data.approvalRequiredProject)).isEqualTo(ProjectAccess.BASIC);
    }

    @Test
    void pendingOrRejectedRequestsDoNotOpenTheProject() {
        data.accessRequest(data.verifiedStudent, data.approvalRequiredProject, RequestStatus.PENDING);
        data.accessRequest(data.unverifiedStudent, data.approvalRequiredProject, RequestStatus.REJECTED);

        assertThat(accessControlService.resolveAccess(data.verifiedStudent, data.approvalRequiredProject)).isEqualTo(ProjectAccess.BASIC);
        assertThat(accessControlService.resolveAccess(data.unverifiedStudent, data.approvalRequiredProject)).isEqualTo(ProjectAccess.BASIC);
    }

    // ----- owner -----

    @Test
    void ownerAlwaysSeesOwnProjects() {
        // the owner in the fixture is not verified, ownership still gives full access
        for (var project : data.allProjects()) {
            assertThat(accessControlService.resolveAccess(data.owner, project)).isEqualTo(ProjectAccess.FULL);
        }
    }

    // ----- lists and views -----

    @Test
    void filterVisibleHidesRestrictedProjects() {
        assertThat(accessControlService.filterVisible(null, data.allProjects()))
                .containsExactly(data.publicProject, data.approvalRequiredProject);
        assertThat(accessControlService.filterVisible(data.unverifiedStudent, data.allProjects()))
                .containsExactly(data.publicProject, data.approvalRequiredProject);
        assertThat(accessControlService.filterVisible(data.verifiedStudent, data.allProjects()))
                .containsExactly(data.publicProject, data.approvalRequiredProject);
        assertThat(accessControlService.filterVisible(data.teamMember, data.allProjects()))
                .containsExactly(data.publicProject, data.aduTeamOnlyProject, data.approvalRequiredProject);
    }

    @Test
    void detailsAreOnlyOpenWithFullAccess() {
        // full project (summary, purpose, experience record) only with FULL access
        assertThat(accessControlService.canSeeDetails(data.teamMember, data.aduTeamOnlyProject)).isTrue();
        assertThat(accessControlService.canSeeDetails(data.verifiedStudent, data.aduTeamOnlyProject)).isFalse();
        assertThat(accessControlService.canSeeDetails(data.verifiedStudent, data.approvalRequiredProject)).isFalse();
        // visitors who are not logged in see only the basic information of PUBLIC projects
        assertThat(accessControlService.canSeeDetails(null, data.publicProject)).isFalse();
        assertThat(accessControlService.canSee(null, data.publicProject)).isTrue();
    }

    @Test
    void hiddenProjectCannotBeSeenAtAll() {
        assertThat(accessControlService.canSee(null, data.aduTeamOnlyProject)).isFalse();
        assertThat(accessControlService.canSee(null, data.approvalRequiredProject)).isTrue();
    }
}
