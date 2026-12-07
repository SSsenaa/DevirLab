package com.devirlab.repository;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, String> {

    @EntityGraph(attributePaths = {"academicUnit", "category"})
    List<Project> findByOwnerOrderByUpdatedDateDesc(User owner);

    @EntityGraph(attributePaths = {"academicUnit", "category", "owner", "keywords"})
    List<Project> findByVisibilitySettingVisibilityLevelOrderByStartDateDesc(VisibilityLevel level);

    Optional<Project> findByProjectIdAndOwner(String projectId, User owner);
}
