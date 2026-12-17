
package com.nettguru.springapp.document.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.document.entity.UploadBatch;

public interface UploadBatchRepository
        extends JpaRepository<UploadBatch, Long> {

    List<UploadBatch> findByClientIdOrderByUploadedAtDesc(Long clientId);

    Optional<UploadBatch> findByIdAndClientId(
            Long id,
            Long clientId
    );

    List<UploadBatch> findByClientIdAndReportingMonthOrderByUploadedAtDesc(
            Long clientId,
            String reportingMonth
    );
}
