
package com.nettguru.springapp.reports.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.reports.entity.ReportDownloadHistory;


public interface ReportDownloadHistoryRepository
        extends JpaRepository<ReportDownloadHistory, Long> {

    List<ReportDownloadHistory> findByReportIdOrderByDownloadedAtDesc(
            Long reportId
    );

    List<ReportDownloadHistory> findByClientIdOrderByDownloadedAtDesc(
            Long clientId
    );

    long countByReportId(Long reportId);
}
