package com.devirlab.repository;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.Project;
import com.devirlab.domain.RequestStatus;
import com.devirlab.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, String> {

    boolean existsByRequesterAndProjectAndRequestStatus(User requester, Project project, RequestStatus requestStatus);
}
