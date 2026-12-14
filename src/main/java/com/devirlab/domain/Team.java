package com.devirlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Domain model class: Team.
 * Attributes: teamId, teamName, createdDate.
 *
 * Associations:
 *  - membership : User 1..* <-> 0..* Team (US-04: the creator is the first member; US-05: a user can be in many teams)
 *  - creator    : the user who created the team; only the creator adds or removes members (US-05)
 *  - develops   : Team 0..1 -> 0..* Project (owned by Project.team, US-11)
 */
@Entity
@Table(name = "teams")
public class Team {

    public static final int NAME_MAX = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "team_id", nullable = false, updatable = false)
    private String teamId;

    @Column(nullable = false, length = NAME_MAX)
    private String teamName;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false, updatable = false)
    private User creator;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "team_members",
            joinColumns = @JoinColumn(name = "team_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> members = new LinkedHashSet<>();

    protected Team() {
    }

    /** US-04: the creator becomes the first member. */
    public Team(String teamName, User creator) {
        this.teamName = teamName;
        this.creator = creator;
        this.members.add(creator);
    }

    @PrePersist
    void onCreate() {
        this.createdDate = LocalDateTime.now();
    }

    public boolean hasMember(User user) {
        return user != null && user.getUserId() != null
                && members.stream().anyMatch(member -> Objects.equals(member.getUserId(), user.getUserId()));
    }

    public boolean isCreatedBy(User user) {
        return user != null && creator != null && Objects.equals(creator.getUserId(), user.getUserId());
    }

    public String getTeamId() {
        return teamId;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public User getCreator() {
        return creator;
    }

    public Set<User> getMembers() {
        return members;
    }
}
