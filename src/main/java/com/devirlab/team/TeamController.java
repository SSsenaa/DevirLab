package com.devirlab.team;

import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.TeamRepository;
import com.devirlab.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.Comparator;
import java.util.Locale;

/**
 * US-04 (create a team) and US-05 (add and remove team members).
 * Only students use teams. Every member sees the team; only the creator changes the member list.
 */
@Controller
@RequestMapping("/teams")
public class TeamController {

    private final TeamRepository teams;
    private final UserRepository users;

    public TeamController(TeamRepository teams, UserRepository users) {
        this.teams = teams;
        this.users = users;
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        User user = student(principal);
        model.addAttribute("teams", teams.findByMembersContainingOrderByTeamNameAsc(user));
        model.addAttribute("nameMax", Team.NAME_MAX);
        return "teams/list";
    }

    /** US-04: team name is required; the creator becomes the first member. */
    @PostMapping
    @Transactional
    public String create(@RequestParam(defaultValue = "") String teamName, Principal principal,
                         Model model, RedirectAttributes redirect) {
        User user = student(principal);
        String name = teamName.strip();
        if (name.isEmpty() || name.length() > Team.NAME_MAX) {
            model.addAttribute("teamName", teamName);
            model.addAttribute("nameError", name.isEmpty()
                    ? "Takım adı zorunludur."
                    : "Takım adı en fazla " + Team.NAME_MAX + " karakter olabilir.");
            return list(principal, model);
        }
        Team team = teams.save(new Team(name, user));
        redirect.addFlashAttribute("notice", "Takım oluşturuldu. Artık üye ekleyebilirsin.");
        return "redirect:/teams/" + team.getTeamId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable String id, Principal principal, Model model) {
        User user = student(principal);
        Team team = memberTeam(id, user);
        model.addAttribute("team", team);
        model.addAttribute("members", team.getMembers().stream()
                .sorted(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER)).toList());
        model.addAttribute("canManage", team.isCreatedBy(user));
        return "teams/detail";
    }

    /** US-05: only the creator adds members; a member must be a verified student account. */
    @PostMapping("/{id}/members")
    @Transactional
    public String addMember(@PathVariable String id, @RequestParam(defaultValue = "") String email,
                            Principal principal, RedirectAttributes redirect) {
        Team team = createdTeam(id, student(principal));
        String address = email.strip().toLowerCase(Locale.ROOT);
        User member = address.isEmpty() ? null : users.findByEmailIgnoreCase(address).orElse(null);
        if (member == null || !member.isVerified()) {
            return error(redirect, id, "Bu e-posta adresiyle doğrulanmış bir DevirLab hesabı bulunamadı.");
        }
        if (member.getRole() != UserRole.STUDENT) {
            return error(redirect, id, "Takımlara yalnızca öğrenci hesapları eklenebilir.");
        }
        if (team.hasMember(member)) {
            return error(redirect, id, member.getFullName() + " zaten bu takımda.");
        }
        team.getMembers().add(member);
        redirect.addFlashAttribute("notice", member.getFullName() + " takıma eklendi.");
        return "redirect:/teams/" + id;
    }

    /** US-05: only the creator removes members; the creator stays, so the team always has a member. */
    @PostMapping("/{id}/members/{userId}/remove")
    @Transactional
    public String removeMember(@PathVariable String id, @PathVariable String userId,
                               Principal principal, RedirectAttributes redirect) {
        Team team = createdTeam(id, student(principal));
        if (team.getCreator().getUserId().equals(userId)) {
            return error(redirect, id, "Takımı kuran kişi takımdan çıkarılamaz.");
        }
        User member = team.getMembers().stream().filter(user -> user.getUserId().equals(userId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        team.getMembers().remove(member);
        redirect.addFlashAttribute("notice", member.getFullName() + " takımdan çıkarıldı.");
        return "redirect:/teams/" + id;
    }

    private static String error(RedirectAttributes redirect, String id, String message) {
        redirect.addFlashAttribute("error", message);
        return "redirect:/teams/" + id;
    }

    private Team memberTeam(String id, User user) {
        Team team = teams.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!team.hasMember(user)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return team;
    }

    private Team createdTeam(String id, User user) {
        Team team = memberTeam(id, user);
        if (!team.isCreatedBy(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return team;
    }

    private User student(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        User user = users.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != UserRole.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

}
