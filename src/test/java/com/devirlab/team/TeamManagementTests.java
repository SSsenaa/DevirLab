package com.devirlab.team;

import com.devirlab.domain.Project;
import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.TeamRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** US-04 (create a team), US-05 (manage members), US-11 (link a project to a team). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeamManagementTests {
    @Autowired MockMvc mvc;
    @Autowired TeamRepository teams;
    @Autowired UserRepository users;
    @Autowired ProjectRepository projects;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;

    private User creator;
    private User member;
    private User outsider;

    @BeforeEach
    void setUp() {
        creator = addUser("creator@stu.adu.edu.tr", UserRole.STUDENT, true);
        member = addUser("member@stu.adu.edu.tr", UserRole.STUDENT, true);
        outsider = addUser("outsider@stu.adu.edu.tr", UserRole.STUDENT, true);
    }

    private User addUser(String email, UserRole role, boolean verified) {
        User account = new User("User " + email.substring(0, email.indexOf('@')), email, role);
        account.setPasswordHash("unused-by-mock-session");
        account.setVerified(verified);
        return users.save(account);
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, User actor) {
        return request.with(user(actor.getEmail())).with(csrf());
    }

    private Team createTeam(String name) throws Exception {
        mvc.perform(as(post("/teams"), creator).param("teamName", name))
                .andExpect(status().is3xxRedirection());
        return teams.findByMembersContainingOrderByTeamNameAsc(creator).stream()
                .filter(team -> team.getTeamName().equals(name.strip())).findFirst().orElseThrow();
    }

    @Test
    void creatorBecomesTheFirstMemberAndNameIsRequired() throws Exception {
        Team team = createTeam("  ADÜ İHA Takımı ");
        assertThat(team.getTeamId()).isNotBlank();
        assertThat(team.getTeamName()).isEqualTo("ADÜ İHA Takımı");
        assertThat(team.hasMember(creator)).isTrue();
        assertThat(team.getMembers()).hasSize(1);
        assertThat(team.getCreatedDate()).isNotNull();

        mvc.perform(as(post("/teams"), creator).param("teamName", "   "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Takım adı zorunludur.")));
        mvc.perform(as(post("/teams"), creator).param("teamName", "x".repeat(Team.NAME_MAX + 1)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("en fazla 120 karakter")));
    }

    @Test
    void creatorAddsAndRemovesMembers() throws Exception {
        Team team = createTeam("Robotik");
        String path = "/teams/" + team.getTeamId();

        mvc.perform(as(post(path + "/members"), creator).param("email", " MEMBER@stu.adu.edu.tr "))
                .andExpect(redirectedUrl(path)).andExpect(flash().attribute("notice", containsString("eklendi")));
        assertThat(team.hasMember(member)).isTrue();
        mvc.perform(as(post(path + "/members"), creator).param("email", member.getEmail()))
                .andExpect(flash().attribute("error", containsString("zaten")));

        mvc.perform(as(post(path + "/members/" + member.getUserId() + "/remove"), creator))
                .andExpect(redirectedUrl(path));
        assertThat(team.hasMember(member)).isFalse();
    }

    @Test
    void onlyVerifiedStudentAccountsCanBeAdded() throws Exception {
        Team team = createTeam("Robotik");
        String path = "/teams/" + team.getTeamId() + "/members";
        addUser("unverified@stu.adu.edu.tr", UserRole.STUDENT, false);
        addUser("advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true);

        mvc.perform(as(post(path), creator).param("email", "nobody@stu.adu.edu.tr"))
                .andExpect(flash().attribute("error", containsString("bulunamadı")));
        mvc.perform(as(post(path), creator).param("email", "unverified@stu.adu.edu.tr"))
                .andExpect(flash().attribute("error", containsString("bulunamadı")));
        mvc.perform(as(post(path), creator).param("email", "advisor@adu.edu.tr"))
                .andExpect(flash().attribute("error", containsString("yalnızca öğrenci")));
        assertThat(team.getMembers()).containsExactly(creator);
    }

    @Test
    void onlyTheCreatorManagesMembersAndTheCreatorStays() throws Exception {
        Team team = createTeam("Robotik");
        String path = "/teams/" + team.getTeamId();
        mvc.perform(as(post(path + "/members"), creator).param("email", member.getEmail()));

        // a member sees the team but cannot change it
        mvc.perform(get(path).with(user(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Robotik")))
                .andExpect(content().string(not(containsString("Takıma ekle"))));
        mvc.perform(as(post(path + "/members"), member).param("email", outsider.getEmail()))
                .andExpect(status().isForbidden());
        mvc.perform(as(post(path + "/members/" + creator.getUserId() + "/remove"), member))
                .andExpect(status().isForbidden());
        // someone outside the team does not even see it
        mvc.perform(get(path).with(user(outsider.getEmail()))).andExpect(status().isNotFound());
        // a team always keeps its creator, so it never becomes empty
        mvc.perform(as(post(path + "/members/" + creator.getUserId() + "/remove"), creator))
                .andExpect(flash().attribute("error", containsString("çıkarılamaz")));
        assertThat(team.hasMember(creator)).isTrue();
    }

    @Test
    void aUserCanBelongToSeveralTeams() throws Exception {
        for (String name : new String[]{"Robotik", "TEKNOFEST İHA"}) {
            Team team = createTeam(name);
            mvc.perform(as(post("/teams/" + team.getTeamId() + "/members"), creator).param("email", member.getEmail()));
        }
        assertThat(teams.findByMembersContainingOrderByTeamNameAsc(member)).extracting(Team::getTeamName)
                .containsExactly("Robotik", "TEKNOFEST İHA");
        mvc.perform(get("/teams").with(user(member.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Robotik")))
                .andExpect(content().string(containsString("TEKNOFEST İHA")));
    }

    @Test
    void advisorsDoNotUseTeamPagesAndStudentsSeeTheLink() throws Exception {
        User advisor = addUser("advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR, true);
        mvc.perform(get("/teams").with(user(advisor.getEmail()))).andExpect(status().isForbidden());
        mvc.perform(get("/my-projects").with(user(creator.getEmail())))
                .andExpect(content().string(containsString("Takımlarım")));
    }

    // ----- US-11: a project has at most one team; only the owner's teams can be selected -----

    private MockHttpServletRequestBuilder projectForm(String path, User actor, String teamId) {
        return as(post(path), actor)
                .param("title", "Sensor network").param("summary", "A campus sensor study")
                .param("purpose", "Measure energy use").param("startDate", "2026-11-27")
                .param("unitId", units.findByUnitName("Mühendislik Fakültesi").orElseThrow().getUnitId())
                .param("categoryId", categories.findByCategoryName("Bitirme Projesi").orElseThrow().getCategoryId())
                .param("teamId", teamId);
    }

    @Test
    void ownerLinksAProjectOnlyToOwnTeams() throws Exception {
        Team own = createTeam("Robotik");
        Team foreign = teams.save(new Team("Başka takım", outsider));

        mvc.perform(projectForm("/my-projects", creator, foreign.getTeamId()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "teamId"));
        mvc.perform(projectForm("/my-projects", creator, own.getTeamId()))
                .andExpect(redirectedUrl("/my-projects"));
        Project project = projects.findByOwnerOrderByUpdatedDateDesc(creator).get(0);
        assertThat(project.getTeam().getTeamId()).isEqualTo(own.getTeamId());

        // the edit form offers only the owner's teams
        mvc.perform(get("/my-projects/" + project.getProjectId() + "/edit").with(user(creator.getEmail())))
                .andExpect(content().string(containsString("Robotik")))
                .andExpect(content().string(not(containsString("Başka takım"))));
        // and the team can be removed again
        mvc.perform(projectForm("/my-projects/" + project.getProjectId(), creator, ""))
                .andExpect(redirectedUrl("/my-projects"));
        assertThat(project.getTeam()).isNull();
    }

    @Test
    void teamOnlyVisibilityNeedsALinkedTeam() throws Exception {
        mvc.perform(projectForm("/my-projects", creator, "")).andExpect(redirectedUrl("/my-projects"));
        Project project = projects.findByOwnerOrderByUpdatedDateDesc(creator).get(0);
        String path = "/my-projects/" + project.getProjectId() + "/visibility";

        mvc.perform(as(post(path), creator).param("visibilityLevel", "ADU_TEAM_ONLY"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("önce projeyi bir takıma bağla")));
        assertThat(project.getVisibilityLevel()).isEqualTo(VisibilityLevel.PUBLIC);

        Team team = createTeam("Robotik");
        project.setTeam(team);
        mvc.perform(as(post(path), creator).param("visibilityLevel", "ADU_TEAM_ONLY"))
                .andExpect(redirectedUrl("/my-projects"));
        assertThat(project.getVisibilityLevel()).isEqualTo(VisibilityLevel.ADU_TEAM_ONLY);
        mvc.perform(get(path).with(user(creator.getEmail())))
                .andExpect(content().string(containsString("Yalnızca proje takımı")))
                .andExpect(content().string(containsString("Proje takımı: Robotik")));
    }
}
