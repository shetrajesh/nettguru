
package com.nettguru.springapp.reports.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.reports.entity.Report;


public interface ReportRepository extends JpaRepository<Report, Long> {

    List<Report> findByClientIdAndStatusAndExpiresAtAfterOrderByReadyAtDesc(
            Long clientId,
            String status,
            Instant currentTime
    );

    Optional<Report> findByIdAndClientIdAndStatusAndExpiresAtAfter(
            Long id,
            Long clientId,
            String status,
            Instant currentTime
    );

    List<Report> findByStatusOrderByUploadedAtDesc(String status);

    List<Report> findByUploadedByIdOrderByUploadedAtDesc(Long uploadedById);

    List<Report> findByReviewedByIdOrderByReviewedAtDesc(Long reviewedById);
}
