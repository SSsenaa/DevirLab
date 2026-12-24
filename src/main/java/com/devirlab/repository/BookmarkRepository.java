package com.devirlab.repository;

import com.devirlab.domain.Bookmark;
import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface BookmarkRepository extends JpaRepository<Bookmark, String> {

    boolean existsByUserAndProject(User user, Project project);

    @Query("select b.project.projectId from Bookmark b where b.user = :user")
    Set<String> findProjectIdsByUser(User user);

    /** US-28 (TASK-34): the user's bookmarks, the most recently saved first. */
    List<Bookmark> findByUserOrderBySavedDateDesc(User user);
}
