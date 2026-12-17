
package com.nettguru.springapp.reports.service;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.entity.TeamMember;
import com.nettguru.springapp.notifications.service.ClientNotificationService;
import com.nettguru.springapp.reports.dto.ReportResponse;
import com.nettguru.springapp.reports.dto.ReviewReportRequest;
import com.nettguru.springapp.reports.dto.UploadReportRequest;
import com.nettguru.springapp.reports.entity.Report;
import com.nettguru.springapp.reports.entity.ReportDownloadHistory;
import com.nettguru.springapp.reports.repository.ReportDownloadHistoryRepository;
import com.nettguru.springapp.reports.repository.ReportRepository;
import com.nettguru.springapp.reports.storgae.ReportStorageService;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;
import com.nettguru.springapp.repository.TeamMemberRepository;
import com.nettguru.springapp.service.EmailService;

@Service
public class ReportService {

    private static final Logger LOGGER =
            Logger.getLogger(ReportService.class.getName());

    private static final String DRAFT = "DRAFT";
    private static final String PENDING_REVIEW = "PENDING_REVIEW";
    private static final String CHANGES_REQUESTED = "CHANGES_REQUESTED";
    private static final String APPROVED = "APPROVED";

    private static final int REPORT_VISIBILITY_DAYS = 30;

    private final ReportRepository reportRepository;
    private final ReportDownloadHistoryRepository downloadHistoryRepository;
    private final ClientRepository clientRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final AdminUserRepository adminUserRepository;
    private final ReportStorageService reportStorageService;
    private final EmailService emailService;
    private final ClientNotificationService notificationService;

    public ReportService(
            ReportRepository reportRepository,
            ReportDownloadHistoryRepository downloadHistoryRepository,
            ClientRepository clientRepository,
            TeamMemberRepository teamMemberRepository,
            AdminUserRepository adminUserRepository,
            ReportStorageService reportStorageService,
            EmailService emailService,
            ClientNotificationService notificationService) {

        this.reportRepository = reportRepository;
        this.downloadHistoryRepository = downloadHistoryRepository;
        this.clientRepository = clientRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.adminUserRepository = adminUserRepository;
        this.reportStorageService = reportStorageService;
        this.emailService = emailService;
        this.notificationService = notificationService;
    }

    // =========================================================
    // ASSOCIATE - UPLOAD REPORT
    // =========================================================

    @Transactional
    public ReportResponse uploadReport(
            UploadReportRequest request,
            MultipartFile file,
            Authentication authentication) throws IOException {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        Client client = clientRepository.findById(request.getClientId())
                .filter(c -> !c.isDeleted())
                .filter(c -> "Active".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active client not found."));

        verifyAssociateAssignment(client, associate);

        int pageCount = reportStorageService.getPageCount(file);

        String storagePath = reportStorageService.storeFile(
                client.getId(),
                request.getReportingMonth(),
                file
        );

        Report report = new Report();

        report.setClient(client);
        report.setReportName(request.getReportName().trim());
        report.setReportingMonth(request.getReportingMonth());
        report.setDescription(request.getDescription());
        report.setOriginalFileName(
                getSafeOriginalFilename(file.getOriginalFilename())
        );
        report.setStoragePath(storagePath);
        report.setFileFormat("PDF");
        report.setFileSizeBytes(file.getSize());
        report.setPageCount(pageCount);
        report.setStatus(DRAFT);
        report.setUploadedBy(associate);

        Report savedReport = reportRepository.save(report);

        return mapReport(savedReport);
    }

    // =========================================================
    // ASSOCIATE - LIST OWN REPORTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<ReportResponse> getMyReports(
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        return reportRepository
                .findByUploadedByIdOrderByUploadedAtDesc(associate.getId())
                .stream()
                .map(this::mapReport)
                .toList();
    }

    // =========================================================
    // ASSOCIATE - SUBMIT REPORT FOR REVIEW
    // =========================================================

    @Transactional
    public ReportResponse submitForReview(
            Long reportId,
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Report not found."));

        if (!report.getUploadedBy().getId().equals(associate.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only submit your own reports.");
        }

        if (!DRAFT.equals(report.getStatus())
                && !CHANGES_REQUESTED.equals(report.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only draft or correction-requested reports can be submitted.");
        }

        report.setStatus(PENDING_REVIEW);
        report.setSubmittedAt(Instant.now());

        report.setReviewedBy(null);
        report.setReviewedAt(null);
        report.setReviewNote(null);
        report.setReadyAt(null);
        report.setExpiresAt(null);

        return mapReport(reportRepository.save(report));
    }

    // =========================================================
    // REVIEWER - LIST PENDING REPORTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<ReportResponse> getPendingReviewReports(
            Authentication authentication) {

        getAuthenticatedReviewer(authentication);

        return reportRepository
                .findByStatusOrderByUploadedAtDesc(PENDING_REVIEW)
                .stream()
                .map(this::mapReport)
                .toList();
    }

    // =========================================================
    // REVIEWER - APPROVE OR REQUEST CORRECTIONS
    // =========================================================

    @Transactional
    public ReportResponse reviewReport(
            Long reportId,
            ReviewReportRequest request,
            Authentication authentication) {

        TeamMember reviewer = getAuthenticatedReviewer(authentication);

        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Report not found."));

        if (!PENDING_REVIEW.equals(report.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This report is not waiting for review.");
        }

        if (report.getUploadedBy().getId().equals(reviewer.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot review your own uploaded report.");
        }

        String decision = request.getDecision().trim().toUpperCase();

        if (!"APPROVE".equals(decision)
                && !"REQUEST_CHANGES".equals(decision)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision must be APPROVE or REQUEST_CHANGES.");
        }

        if ("REQUEST_CHANGES".equals(decision)
                && (request.getReviewNote() == null
                || request.getReviewNote().isBlank())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A review note is required when requesting corrections.");
        }

        Instant now = Instant.now();

        report.setReviewedBy(reviewer);
        report.setReviewedAt(now);
        report.setReviewNote(request.getReviewNote());

        if ("APPROVE".equals(decision)) {

            report.setStatus(APPROVED);
            report.setReadyAt(now);
            report.setExpiresAt(
                    now.plus(REPORT_VISIBILITY_DAYS, ChronoUnit.DAYS)
            );

        } else {

            report.setStatus(CHANGES_REQUESTED);
            report.setReadyAt(null);
            report.setExpiresAt(null);
        }

        Report savedReport = reportRepository.save(report);

        // Create the in-app notification when the report is approved.
        if ("APPROVE".equals(decision)) {
            Client client = savedReport.getClient();

            notificationService.createNotification(
                    client,
                    "REPORT_READY",
                    "Your report is ready",
                    "The report \"" + savedReport.getReportName()
                            + "\" for " + savedReport.getReportingMonth()
                            + " is now available to view and download.",
                    "REPORT",
                    savedReport.getId()
            );

            // Send the report-ready email only after approval commits.
            scheduleReportReadyEmail(savedReport);
        }

        return mapReport(savedReport);
    }

    // =========================================================
    // SCHEDULE REPORT-READY EMAIL AFTER TRANSACTION COMMIT
    // =========================================================

    private void scheduleReportReadyEmail(Report report) {

        Client client = report.getClient();

        if (!client.isReportReadyNotification()) {
            return;
        }

        String recipientEmail = client.getEmail();
        String recipientName = client.getFirstName();
        String reportName = report.getReportName();
        String reportingMonth = report.getReportingMonth();
        Long reportId = report.getId();

        if (recipientEmail == null || recipientEmail.isBlank()) {
            LOGGER.warning(
                    "Report-ready email skipped because the client email is missing. "
                    + "Report ID: " + reportId
            );
            return;
        }

        Runnable sendEmail = () -> {
            try {
                emailService.sendReportReadyEmail(
                        recipientEmail,
                        recipientName,
                        reportName,
                        reportingMonth,
                        reportId
                );
            } catch (Exception exception) {
                LOGGER.log(
                        Level.SEVERE,
                        "Report was approved, but the report-ready email "
                                + "could not be sent. Report ID: " + reportId,
                        exception
                );
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sendEmail.run();
                        }
                    }
            );

        } else {
            LOGGER.warning(
                    "No active transaction synchronization for report "
                            + reportId
                            + ". Report-ready email was not scheduled."
            );
        }
    }

    // =========================================================
    // CLIENT - LIST APPROVED REPORTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<ReportResponse> getClientReports(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return reportRepository
                .findByClientIdAndStatusAndExpiresAtAfterOrderByReadyAtDesc(
                        client.getId(),
                        APPROVED,
                        Instant.now()
                )
                .stream()
                .map(this::mapReport)
                .toList();
    }

    // =========================================================
    // CLIENT - GET REPORT DETAILS
    // =========================================================

    @Transactional(readOnly = true)
    public ReportResponse getClientReport(
            Long reportId,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        Report report = getAvailableClientReport(reportId, client);

        return mapReport(report);
    }

    // =========================================================
    // CLIENT - DOWNLOAD REPORT
    // =========================================================

    @Transactional
    public Resource downloadClientReport(
            Long reportId,
            Authentication authentication) throws IOException {

        Client client = getAuthenticatedClient(authentication);

        Report report = getAvailableClientReport(reportId, client);

        Resource resource = reportStorageService.loadFile(
                report.getStoragePath()
        );

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(
                        authentication.getName(),
                        "CLIENT"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Client account not found."));

        ReportDownloadHistory history = new ReportDownloadHistory();

        history.setReport(report);
        history.setClient(client);
        history.setDownloadedBy(admin);

        downloadHistoryRepository.save(history);

        return resource;
    }

    // =========================================================
    // GET AVAILABLE CLIENT REPORT
    // =========================================================

    private Report getAvailableClientReport(
            Long reportId,
            Client client) {

        return reportRepository
                .findByIdAndClientIdAndStatusAndExpiresAtAfter(
                        reportId,
                        client.getId(),
                        APPROVED,
                        Instant.now()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Report not found or no longer available."));
    }

    // =========================================================
    // AUTHENTICATED ASSOCIATE
    // =========================================================

    private TeamMember getAuthenticatedAssociate(
            Authentication authentication) {

        validateAuthentication(authentication);

        boolean isAssociate = authentication.getAuthorities().stream()
                .anyMatch(a ->
                        "ROLE_ASSOCIATE".equals(a.getAuthority()));

        if (!isAssociate) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Associates can perform this action.");
        }

        String email = authentication.getName();

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(
                        email,
                        "ASSOCIATE"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Associate account not found."));

        if (!admin.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is disabled.");
        }

        TeamMember associate = teamMemberRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Associate team member record not found."));

        verifyTeamMember(associate, "ASSOCIATE");

        return associate;
    }

    // =========================================================
    // AUTHENTICATED REVIEWER
    // =========================================================

    private TeamMember getAuthenticatedReviewer(
            Authentication authentication) {

        validateAuthentication(authentication);

        boolean isReviewer = authentication.getAuthorities().stream()
                .anyMatch(a ->
                        "ROLE_REVIEWER".equals(a.getAuthority()));

        if (!isReviewer) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Reviewers can perform this action.");
        }

        String email = authentication.getName();

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(
                        email,
                        "REVIEWER"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Reviewer account not found."));

        if (!admin.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is disabled.");
        }

        TeamMember reviewer = teamMemberRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reviewer team member record not found."));

        verifyTeamMember(reviewer, "REVIEWER");

        return reviewer;
    }

    // =========================================================
    // AUTHENTICATED CLIENT
    // =========================================================

    private Client getAuthenticatedClient(
            Authentication authentication) {

        validateAuthentication(authentication);

        boolean isClient = authentication.getAuthorities().stream()
                .anyMatch(a ->
                        "ROLE_CLIENT".equals(a.getAuthority()));

        if (!isClient) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only clients can perform this action.");
        }

        String email = authentication.getName();

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(
                        email,
                        "CLIENT"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Client account not found."));

        if (!admin.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is disabled.");
        }

        Client client = clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Client record not found."));

        if (!"Active".equalsIgnoreCase(client.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your client account is not active.");
        }

        return client;
    }

    // =========================================================
    // COMMON AUTHENTICATION VALIDATION
    // =========================================================

    private void validateAuthentication(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }
    }

    // =========================================================
    // TEAM MEMBER VALIDATION
    // =========================================================

    private void verifyTeamMember(
            TeamMember member,
            String expectedRole) {

        if (!expectedRole.equalsIgnoreCase(member.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Team member does not have the required role.");
        }

        if (!"Active".equalsIgnoreCase(member.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your team member account is not active.");
        }

        if (!"Accepted".equalsIgnoreCase(member.getInvitationStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your invitation has not been accepted.");
        }
    }

    // =========================================================
    // VERIFY ASSOCIATE ASSIGNMENT
    // =========================================================

    private void verifyAssociateAssignment(
            Client client,
            TeamMember associate) {

        if (!isAssignedToClient(client, associate)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not assigned to this client.");
        }
    }

    private boolean isAssignedToClient(
            Client client,
            TeamMember associate) {

        String associateName = (
                associate.getFirstName()
                + " "
                + associate.getLastName()
        ).trim();

        return matchesName(
                client.getPrimaryAssociate(),
                associateName
        ) || matchesName(
                client.getBackupAssociate(),
                associateName
        );
    }

    private boolean matchesName(
            String assignedName,
            String associateName) {

        return assignedName != null
                && associateName != null
                && assignedName.trim().equalsIgnoreCase(
                        associateName.trim());
    }

    // =========================================================
    // SAFE ORIGINAL FILENAME
    // =========================================================

    private String getSafeOriginalFilename(String filename) {

        if (filename == null || filename.isBlank()) {
            return "report.pdf";
        }

        String safeFilename = filename.replace("\\", "/");

        int lastSlash = safeFilename.lastIndexOf('/');

        if (lastSlash >= 0) {
            safeFilename = safeFilename.substring(lastSlash + 1);
        }

        return safeFilename;
    }

    // =========================================================
    // MAP REPORT RESPONSE
    // =========================================================

    private ReportResponse mapReport(Report report) {

        ReportResponse response = new ReportResponse();

        response.setId(report.getId());
        response.setReportName(report.getReportName());
        response.setReportingMonth(report.getReportingMonth());
        response.setDescription(report.getDescription());

        response.setOriginalFileName(
                report.getOriginalFileName()
        );

        response.setFileFormat(report.getFileFormat());
        response.setFileSizeBytes(report.getFileSizeBytes());
        response.setPageCount(report.getPageCount());

        response.setStatus(report.getStatus());
        response.setReadyAt(report.getReadyAt());
        response.setExpiresAt(report.getExpiresAt());

        return response;
    }
}
