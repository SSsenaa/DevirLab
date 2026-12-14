package com.devirlab.access;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.domain.VisibilitySetting;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.AccessRequestRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.TeamRepository;
import com.devirlab.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Test data for TASK-23 tests: users with different verification states and one project per visibility level. */
@TestComponent
class AccessTestFixture {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private AcademicUnitRepository academicUnitRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private AccessRequestRepository accessRequestRepository;
    @Autowired
    private TeamRepository teamRepository;

    User owner;
    User verifiedStudent;
    User unverifiedStudent;
    User verifiedOutsider;
    User teamMember;
    User unverifiedTeamMember;
    Team team;
    Project publicProject;
    Project aduTeamOnlyProject;
    Project approvalRequiredProject;

    void create() {
        owner = user("Project Owner", "owner@stu.adu.edu.tr", false);
        verifiedStudent = user("Verified Student", "verified@stu.adu.edu.tr", true);
        unverifiedStudent = user("Unverified Student", "unverified@stu.adu.edu.tr", false);
        // verified flag set, but not an ADÜ address (e.g. added manually to the database)
        verifiedOutsider = user("Outside User", "outsider@gmail.com", true);
        teamMember = user("Team Member", "member@stu.adu.edu.tr", true);
        unverifiedTeamMember = user("Unverified Member", "unverified.member@stu.adu.edu.tr", false);

        // The project's team: created by the owner, with one verified and one unverified member.
        team = new Team("Test Team", owner);
        team.getMembers().add(teamMember);
        team.getMembers().add(unverifiedTeamMember);
        team = teamRepository.save(team);

        AcademicUnit unit = academicUnitRepository.save(new AcademicUnit("Test Unit " + System.nanoTime()));
        Category category = categoryRepository.save(new Category("Test Category " + System.nanoTime()));

        publicProject = project("Public Project", VisibilityLevel.PUBLIC, unit, category);
        aduTeamOnlyProject = project("ADU Team Only Project", VisibilityLevel.ADU_TEAM_ONLY, unit, category);
        approvalRequiredProject = project("Approval Required Project", VisibilityLevel.APPROVAL_REQUIRED, unit, category);
    }

    List<Project> allProjects() {
        return List.of(publicProject, aduTeamOnlyProject, approvalRequiredProject);
    }

    void accessRequest(User requester, Project project, RequestStatus status) {
        AccessRequest request = new AccessRequest(requester, project, "Please give me access.");
        request.setRequestStatus(status);
        if (status != RequestStatus.PENDING) {
            request.setEvaluator(project.getOwner());
            request.setResponseDate(LocalDateTime.now());
        }
        accessRequestRepository.save(request);
    }

    private User user(String name, String email, boolean verified) {
        User user = new User(name, email, UserRole.STUDENT);
        user.setPasswordHash("not-used-in-these-tests");
        user.setVerified(verified);
        return userRepository.save(user);
    }

    private Project project(String title, VisibilityLevel level, AcademicUnit unit, Category category) {
        Project project = new Project();
        project.setTitle(title);
        project.setSummary("Summary of " + title);
        project.setPurpose("Purpose of " + title);
        project.setStartDate(LocalDate.of(2025, 2, 10));
        project.setOwner(owner);
        project.setAcademicUnit(unit);
        project.setCategory(category);
        project.setVisibilitySetting(new VisibilitySetting(level));
        project.setTeam(team);
        return projectRepository.save(project);
    }
}
