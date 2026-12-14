package com.devirlab.repository;

import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeamRepository extends JpaRepository<Team, String> {

    /** Teams the user belongs to (US-11: only these can be linked to the user's projects). */
    List<Team> findByMembersContainingOrderByTeamNameAsc(User member);

    boolean existsByTeamIdAndMembersContaining(String teamId, User member);
}
