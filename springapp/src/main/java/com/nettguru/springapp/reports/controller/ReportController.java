
package com.nettguru.springapp.reports.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.nettguru.springapp.reports.dto.ReportResponse;
import com.nettguru.springapp.reports.dto.ReviewReportRequest;
import com.nettguru.springapp.reports.dto.UploadReportRequest;
import com.nettguru.springapp.reports.service.ReportService;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    // =========================================================
    // ASSOCIATE - UPLOAD REPORT
    // POST /api/associate/reports
    // =========================================================

    @PostMapping(
            value = "/associate/reports",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ReportResponse uploadReport(
            @RequestParam("clientId") Long clientId,
            @RequestParam("reportName") String reportName,
            @RequestParam("reportingMonth") String reportingMonth,
            @RequestParam(value = "description", required = false)
                    String description,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) throws IOException {

        UploadReportRequest request = new UploadReportRequest();

        request.setClientId(clientId);
        request.setReportName(reportName);
        request.setReportingMonth(reportingMonth);
        request.setDescription(description);

        return reportService.uploadReport(
                request,
                file,
                authentication
        );
    }

    // =========================================================
    // ASSOCIATE - GET OWN REPORTS
    // GET /api/associate/reports
    // =========================================================

    @GetMapping("/associate/reports")
    public List<ReportResponse> getMyReports(
            Authentication authentication) {

        return reportService.getMyReports(authentication);
    }

    // =========================================================
    // ASSOCIATE - SUBMIT REPORT FOR REVIEW
    // PATCH /api/associate/reports/{id}/submit
    // =========================================================

    @PatchMapping("/associate/reports/{id}/submit")
    public ReportResponse submitForReview(
            @PathVariable Long id,
            Authentication authentication) {

        return reportService.submitForReview(
                id,
                authentication
        );
    }

    // =========================================================
    // REVIEWER - GET PENDING REPORTS
    // GET /api/reviewer/reports/pending
    // =========================================================

    @GetMapping("/reviewer/reports/pending")
    public List<ReportResponse> getPendingReviewReports(
            Authentication authentication) {

        return reportService.getPendingReviewReports(authentication);
    }

    // =========================================================
    // REVIEWER - APPROVE OR REQUEST CORRECTIONS
    // PATCH /api/reviewer/reports/{id}/review
    // =========================================================

    @PatchMapping("/reviewer/reports/{id}/review")
    public ReportResponse reviewReport(
            @PathVariable Long id,
            @RequestBody ReviewReportRequest request,
            Authentication authentication) {

        return reportService.reviewReport(
                id,
                request,
                authentication
        );
    }

    // =========================================================
    // CLIENT - GET APPROVED REPORTS
    // GET /api/client/reports
    // =========================================================

    @GetMapping("/client/reports")
    public List<ReportResponse> getClientReports(
            Authentication authentication) {

        return reportService.getClientReports(authentication);
    }

    // =========================================================
    // CLIENT - GET REPORT DETAILS
    // GET /api/client/reports/{id}
    // =========================================================

    @GetMapping("/client/reports/{id}")
    public ReportResponse getClientReport(
            @PathVariable Long id,
            Authentication authentication) {

        return reportService.getClientReport(
                id,
                authentication
        );
    }

    // =========================================================
    // CLIENT - DOWNLOAD REPORT
    // GET /api/client/reports/{id}/download
    // =========================================================

    @GetMapping("/client/reports/{id}/download")
    public ResponseEntity<Resource> downloadClientReport(
            @PathVariable Long id,
            Authentication authentication) throws IOException {

        Resource resource = reportService.downloadClientReport(
                id,
                authentication
        );

        ContentDisposition disposition =
                ContentDisposition.attachment()
                        .filename(resource.getFilename() != null
                                ? resource.getFilename()
                                : "report.pdf")
                        .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        disposition.toString()
                )
                .body(resource);
    }
}
