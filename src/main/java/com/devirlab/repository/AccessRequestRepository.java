package com.devirlab.repository;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, String> {

    boolean existsByRequesterAndProjectAndRequestStatus(User requester, Project project, RequestStatus requestStatus);

    /** US-22: requests with the given status for the projects of one owner, oldest first. */
    List<AccessRequest> findByProjectOwnerAndRequestStatusOrderByRequestDateAsc(User owner, RequestStatus requestStatus);

    /** US-23: all requests one user sent, newest first. */
    List<AccessRequest> findByRequesterOrderByRequestDateDesc(User requester);
}
