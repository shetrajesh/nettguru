
package com.nettguru.springapp.request.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.request.entity.RequestSubmission;

public interface RequestSubmissionRepository
        extends JpaRepository<RequestSubmission, Long> {

    // Retrieve submission history for a particular request.
    List<RequestSubmission> findByClientRequestIdOrderBySubmittedAtDesc(
            Long requestId
    );

    // Check whether a document has already been submitted for a request.
    boolean existsByClientRequestIdAndDocumentId(
            Long requestId,
            Long documentId
    );
}
