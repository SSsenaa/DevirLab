package com.devirlab.access;

import com.devirlab.auth.UniversityEmailPolicy;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.AccessRequestRepository;
import com.devirlab.repository.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * US-20 Project access control, without a database:
 * the access request and team repositories are Mockito test doubles.
 */
@ExtendWith(MockitoExtension.class)
class AccessControlServiceUnitTest {

    @Mock AccessRequestRepository accessRequests;
    @Mock TeamRepository teams;

    private AccessControlService service;
    private final User owner = user("u-owner", "sahip@stu.adu.edu.tr", UserRole.STUDENT, true);
    private final User student = user("u-student", "ogrenci@stu.adu.edu.tr", UserRole.STUDENT, true);

    @BeforeEach
    void setUp() {
        service = new AccessControlService(accessRequests, new UniversityEmailPolicy("adu.edu.tr"), teams);
    }

    @Test
    void publicProjectShowsBasicInformationToVisitorsAndEverythingToSignedInUsers() {
        Project project = project(VisibilityLevel.PUBLIC);

        assertThat(service.resolveAccess(null, project)).isEqualTo(ProjectAccess.BASIC);
        assertThat(service.resolveAccess(student, project)).isEqualTo(ProjectAccess.FULL);
        assertThat(service.resolveAccess(owner, project)).isEqualTo(ProjectAccess.FULL);
    }

    @Test
    void restrictedProjectShowsBasicInformationUntilTheRequestIsApproved() {
        Project project = project(VisibilityLevel.APPROVAL_REQUIRED);
        User approved = user("u-approved", "onayli@stu.adu.edu.tr", UserRole.STUDENT, true);
        when(accessRequests.existsByRequesterAndProjectAndRequestStatus(student, project, RequestStatus.APPROVED)).thenReturn(false);
        when(accessRequests.existsByRequesterAndProjectAndRequestStatus(approved, project, RequestStatus.APPROVED)).thenReturn(true);

        assertThat(service.resolveAccess(null, project)).isEqualTo(ProjectAccess.BASIC);
        assertThat(service.resolveAccess(student, project)).isEqualTo(ProjectAccess.BASIC);
        assertThat(service.resolveAccess(approved, project)).isEqualTo(ProjectAccess.FULL);
        assertThat(service.resolveAccess(owner, project)).isEqualTo(ProjectAccess.FULL);
    }

    @Test
    void teamOnlyProjectIsHiddenFromEveryoneOutsideTheTeam() {
        Project project = project(VisibilityLevel.ADU_TEAM_ONLY);
        Team team = team("t1");
        project.setTeam(team);
        User member = user("u-member", "uye@stu.adu.edu.tr", UserRole.STUDENT, true);
        when(teams.existsByTeamIdAndMembersContaining("t1", member)).thenReturn(true);
        when(teams.existsByTeamIdAndMembersContaining("t1", student)).thenReturn(false);

        assertThat(service.resolveAccess(null, project)).isEqualTo(ProjectAccess.NONE);
        assertThat(service.resolveAccess(student, project)).isEqualTo(ProjectAccess.NONE);
        assertThat(service.resolveAccess(member, project)).isEqualTo(ProjectAccess.FULL);
        assertThat(service.resolveAccess(owner, project)).isEqualTo(ProjectAccess.FULL);
        assertThat(service.canSee(student, project)).isFalse();
    }

    @Test
    void unverifiedTeamMemberIsNotTreatedAsAMember() {
        Project project = project(VisibilityLevel.ADU_TEAM_ONLY);
        project.setTeam(team("t1"));
        User unverified = user("u-new", "yeni@stu.adu.edu.tr", UserRole.STUDENT, false);

        assertThat(service.resolveAccess(unverified, project)).isEqualTo(ProjectAccess.NONE);
        verifyNoInteractions(teams);
    }

    @Test
    void assignedAdvisorReadsTheProjectAtEveryLevelButOtherAdvisorsDoNot() {
        User advisor = user("u-advisor", "danisman@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true);
        User otherAdvisor = user("u-other", "diger@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true);
        Project project = project(VisibilityLevel.ADU_TEAM_ONLY);
        project.setAdvisor(advisor);

        assertThat(service.resolveAccess(advisor, project)).isEqualTo(ProjectAccess.FULL);
        assertThat(service.resolveAccess(otherAdvisor, project)).isEqualTo(ProjectAccess.NONE);
    }

    @Test
    void projectWithoutAVisibilityLevelOrWithoutAProjectIsHidden() {
        Project project = project(VisibilityLevel.PUBLIC);
        project.setVisibilitySetting(null);

        assertThat(service.resolveAccess(student, project)).isEqualTo(ProjectAccess.NONE);
        assertThat(service.resolveAccess(student, null)).isEqualTo(ProjectAccess.NONE);
    }

    @Test
    void listsKeepOnlyTheProjectsTheViewerMaySee() {
        Project open = project(VisibilityLevel.PUBLIC);
        Project restricted = project(VisibilityLevel.APPROVAL_REQUIRED);
        Project teamOnly = project(VisibilityLevel.ADU_TEAM_ONLY);

        assertThat(service.filterVisible(null, List.of(open, restricted, teamOnly))).containsExactly(open, restricted);
        assertThat(service.canSeeDetails(null, open)).isFalse();
        assertThat(service.canSeeDetails(student, open)).isTrue();
    }

    @Test
    void approvalIsNotLookedUpForAVisitorOrAnUnsavedProject() {
        Project unsaved = new Project();
        unsaved.setOwner(owner);
        unsaved.setVisibilitySetting(new VisibilitySetting(VisibilityLevel.APPROVAL_REQUIRED));

        assertThat(service.hasApprovedAccess(null, project(VisibilityLevel.APPROVAL_REQUIRED))).isFalse();
        assertThat(service.hasApprovedAccess(student, unsaved)).isFalse();
        verifyNoInteractions(accessRequests);
    }

    private Project project(VisibilityLevel level) {
        Project project = new Project();
        ReflectionTestUtils.setField(project, "projectId", "p-" + level);
        project.setOwner(owner);
        project.setVisibilitySetting(new VisibilitySetting(level));
        return project;
    }

    private Team team(String id) {
        Team team = new Team("Takım", owner);
        ReflectionTestUtils.setField(team, "teamId", id);
        return team;
    }

    private static User user(String id, String email, UserRole role, boolean verified) {
        User user = new User("Test " + id, email, role);
        ReflectionTestUtils.setField(user, "userId", id);
        user.setVerified(verified);
        return user;
    }
}
