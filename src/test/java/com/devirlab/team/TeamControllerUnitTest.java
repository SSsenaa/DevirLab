package com.devirlab.team;

import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.TeamRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** US-04 and US-05, without a database. */
@ExtendWith(MockitoExtension.class)
class TeamControllerUnitTest {

    @Mock TeamRepository teams;
    @Mock UserRepository users;
    @InjectMocks TeamController controller;

    private final Principal principal = () -> "creator@stu.adu.edu.tr";
    private User creator;

    @BeforeEach
    void signedInStudent() {
        creator = student("u1", "creator@stu.adu.edu.tr");
    }

    private User student(String id, String email) {
        User user = mock(User.class);
        lenient().when(user.getUserId()).thenReturn(id);
        lenient().when(user.getRole()).thenReturn(UserRole.STUDENT);
        lenient().when(user.getFullName()).thenReturn("Student " + id);
        lenient().when(user.isVerified()).thenReturn(true);
        lenient().when(users.findByEmailIgnoreCase(email)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void newTeamStartsWithItsCreator() {
        when(teams.save(any(Team.class))).thenAnswer(call -> call.getArgument(0));
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

        controller.create("  Robotik  ", principal, new ConcurrentModel(), redirect);

        assertThat(redirect.getFlashAttributes().get("notice").toString()).startsWith("Takım oluşturuldu");
    }

    @Test
    void emptyNameAndTooLongNameAreRejected() {
        when(teams.findByMembersContainingOrderByTeamNameAsc(creator)).thenReturn(List.of());

        for (String name : List.of("   ", "a".repeat(Team.NAME_MAX + 1))) {
            ConcurrentModel model = new ConcurrentModel();
            String view = controller.create(name, principal, model, new RedirectAttributesModelMap());

            assertThat(view).isEqualTo("teams/list");
            assertThat(model.getAttribute("nameError")).isNotNull();
        }
        verify(teams, never()).save(any(Team.class));
    }

    @Test
    void theSameStudentIsNotAddedTwice() {
        Team team = new Team("Robotik", creator);
        User member = student("u2", "member@stu.adu.edu.tr");
        when(teams.findById("t1")).thenReturn(Optional.of(team));

        controller.addMember("t1", "member@stu.adu.edu.tr", principal, new RedirectAttributesModelMap());
        RedirectAttributesModelMap second = new RedirectAttributesModelMap();
        controller.addMember("t1", "member@stu.adu.edu.tr", principal, second);

        assertThat(team.getMembers()).containsExactly(creator, member);
        assertThat(second.getFlashAttributes().get("error").toString()).contains("zaten bu takımda");
    }

    @Test
    void theCreatorCannotBeRemoved() {
        Team team = new Team("Robotik", creator);
        when(teams.findById("t1")).thenReturn(Optional.of(team));
        RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

        controller.removeMember("t1", "u1", principal, redirect);

        assertThat(team.getMembers()).containsExactly(creator);
        assertThat(redirect.getFlashAttributes().get("error")).isNotNull();
    }
}
