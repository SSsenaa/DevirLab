package com.devirlab.access;

import com.devirlab.auth.UniversityEmailPolicy;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AccessRequestRepository;
import com.devirlab.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * TASK-23 (US-20): project access control according to visibility levels and user verification status.
 *
 * <pre>
 * Visibility level     | visitor (not logged in) | logged-in user             | team member, advisor | owner
 * ---------------------+-------------------------+----------------------------+----------------------+------
 * PUBLIC               | BASIC                   | FULL                       | FULL                 | FULL
 * ADU_TEAM_ONLY        | NONE (hidden)           | NONE (hidden)              | FULL                 | FULL
 * APPROVAL_REQUIRED    | BASIC                   | BASIC (FULL if approved)   | FULL                 | FULL
 * </pre>
 *
 * ADU_TEAM_ONLY: only the owner, the project's advisor and the members of the project's team (Team, US-04/05/11). Team members read their team's projects
 * without an access request; a project with no team is visible only to its owner and advisor at this level.
 *
 * Advisor (US-12): the academic advisor of a project reads that project at every level without an access request.
 * For all other projects an advisor is an ordinary logged-in user.
 *
 * Team decision: visitors who are not logged in see PUBLIC projects only with their basic
 * information (title, year, category, academic unit); the summary, purpose and experience
 * record need a login, so project knowledge stays inside the university.
 *
 * "Approved" means the viewer has an AccessRequest for the project with status APPROVED
 * (the request workflow itself is US-21/US-22, Sprint 2).
 *
 * Use this service whenever a project is listed or shown, e.g.
 *   accessControlService.filterVisible(viewer, projects)  or  accessControlService.resolveAccess(viewer, project)
 * The viewer may be null (visitor who is not logged in).
 */
@Service
@Transactional(readOnly = true)
public class AccessControlService {

    private final AccessRequestRepository accessRequestRepository;
    private final UniversityEmailPolicy universityEmailPolicy;
    private final TeamRepository teamRepository;

    public AccessControlService(AccessRequestRepository accessRequestRepository,
                                UniversityEmailPolicy universityEmailPolicy, TeamRepository teamRepository) {
        this.accessRequestRepository = accessRequestRepository;
        this.universityEmailPolicy = universityEmailPolicy;
        this.teamRepository = teamRepository;
    }

    public ProjectAccess resolveAccess(User viewer, Project project) {
        if (project == null) {
            return ProjectAccess.NONE;
        }
        if (project.isOwnedBy(viewer) || isTeamMember(viewer, project)
                || isProjectAdvisor(viewer, project)) {
            return ProjectAccess.FULL;
        }

        VisibilityLevel level = project.getVisibilityLevel();
        if (level == null) {
            return ProjectAccess.NONE; // no visibility setting: safest choice is to hide it
        }

        return switch (level) {
            case PUBLIC -> viewer != null ? ProjectAccess.FULL : ProjectAccess.BASIC;
            case ADU_TEAM_ONLY -> ProjectAccess.NONE; // owner, team members and advisor were handled above
            case APPROVAL_REQUIRED -> hasApprovedAccess(viewer, project) ? ProjectAccess.FULL : ProjectAccess.BASIC;
        };
    }

    /** True if the project appears for this viewer at all (in lists, search results, detail page). */
    public boolean canSee(User viewer, Project project) {
        return resolveAccess(viewer, project) != ProjectAccess.NONE;
    }

    /** True if the viewer may read the full project, including the experience record. */
    public boolean canSeeDetails(User viewer, Project project) {
        return resolveAccess(viewer, project) == ProjectAccess.FULL;
    }

    /** Keeps only the projects the viewer is allowed to see. */
    public List<Project> filterVisible(User viewer, Collection<Project> projects) {
        return projects.stream()
                .filter(project -> canSee(viewer, project))
                .toList();
    }

    /** Verified user whose email belongs to the university (ADÜ). */
    public boolean isVerifiedAduUser(User viewer) {
        return viewer != null
                && viewer.isVerified()
                && universityEmailPolicy.isUniversityEmail(viewer.getEmail());
    }

    /** Verified member of the team that develops the project (US-11). */
    public boolean isTeamMember(User viewer, Project project) {
        return isVerifiedAduUser(viewer)
                && project.getTeam() != null
                && teamRepository.existsByTeamIdAndMembersContaining(project.getTeam().getTeamId(), viewer);
    }

    /** Verified academic advisor who was assigned to this project by its owner (US-12). */
    public boolean isProjectAdvisor(User viewer, Project project) {
        return isVerifiedAduUser(viewer) && viewer.isAcademicAdvisor() && project.isAdvisedBy(viewer);
    }

    /** True if the viewer's access request for this project has been approved by the owner. */
    public boolean hasApprovedAccess(User viewer, Project project) {
        return viewer != null
                && viewer.getUserId() != null
                && project.getProjectId() != null
                && accessRequestRepository.existsByRequesterAndProjectAndRequestStatus(
                        viewer, project, RequestStatus.APPROVED);
    }
}
