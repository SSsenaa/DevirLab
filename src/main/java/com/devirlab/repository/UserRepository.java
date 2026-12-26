package com.devirlab.repository;

import com.devirlab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByPersonalEmailIgnoreCase(String email);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.fullName = :fullName, u.academicTitle = :academicTitle, u.graduated = :graduated "
            + "where u.userId = :id")
    void updateProfile(String id, String fullName, String academicTitle, boolean graduated);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.passwordHash = :passwordHash where u.userId = :id")
    void updatePassword(String id, String passwordHash);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.personalEmail = :address where u.userId = :id "
            + "and coalesce(u.personalEmail, u.email) = :previous")
    int changeLoginEmail(String id, String previous, String address);

    boolean existsByEmailIgnoreCase(String email);

    /** US-12: the users who can be selected as a project's advisor (verified ACADEMIC_ADVISOR accounts). */
    @Query("select u from User u where u.role = com.devirlab.domain.UserRole.ACADEMIC_ADVISOR "
            + "and u.isVerified = true order by u.fullName, u.email")
    List<User> findSelectableAdvisors();
}
