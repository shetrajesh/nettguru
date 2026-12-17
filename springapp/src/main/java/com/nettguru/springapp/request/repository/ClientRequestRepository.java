
package com.nettguru.springapp.request.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.request.entity.ClientRequest;

public interface ClientRequestRepository
        extends JpaRepository<ClientRequest, Long> {

    // Get all requests belonging to a particular client.
    List<ClientRequest> findByClientIdOrderByCreatedAtDesc(Long clientId);

    // Get requests created by a particular Associate.
    List<ClientRequest> findByCreatedByIdOrderByCreatedAtDesc(Long associateId);

    // Find a request belonging to a particular client.
    Optional<ClientRequest> findByIdAndClientId(
            Long requestId,
            Long clientId
    );

    // Get requests belonging to a client with a specific status.
    List<ClientRequest> findByClientIdAndStatusOrderByCreatedAtDesc(
            Long clientId,
            String status
    );
}
