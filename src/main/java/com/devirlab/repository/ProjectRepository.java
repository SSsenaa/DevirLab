package com.devirlab.repository;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, String> {

    @EntityGraph(attributePaths = {"academicUnit", "category"})
    List<Project> findByOwnerOrderByUpdatedDateDesc(User owner);

    Optional<Project> findByProjectIdAndOwner(String projectId, User owner);
}
