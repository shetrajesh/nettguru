
package com.nettguru.springapp.request.service;

import java.io.IOException;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.document.dto.DocumentUploadResponse;
import com.nettguru.springapp.document.entity.Document;
import com.nettguru.springapp.document.repository.DocumentRepository;
import com.nettguru.springapp.document.service.DocumentUploadService;
import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.entity.TeamMember;
import com.nettguru.springapp.notifications.service.ClientNotificationService;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;
import com.nettguru.springapp.repository.TeamMemberRepository;
import com.nettguru.springapp.request.dto.CreateRequestRequest;
import com.nettguru.springapp.request.dto.RequestResponse;
import com.nettguru.springapp.request.dto.RequestSubmissionResponse;
import com.nettguru.springapp.request.dto.UpdateRequestStatusRequest;
import com.nettguru.springapp.request.entity.ClientRequest;
import com.nettguru.springapp.request.entity.RequestSubmission;
import com.nettguru.springapp.request.repository.ClientRequestRepository;
import com.nettguru.springapp.request.repository.RequestSubmissionRepository;
import com.nettguru.springapp.service.EmailService;

@Service
@Transactional
public class RequestService {

    private static final Logger LOGGER =
            Logger.getLogger(RequestService.class.getName());

    private final ClientRequestRepository clientRequestRepository;
    private final RequestSubmissionRepository requestSubmissionRepository;
    private final ClientRepository clientRepository;
    private final AdminUserRepository adminUserRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final DocumentRepository documentRepository;
    private final DocumentUploadService documentUploadService;
    private final EmailService emailService;
    private final ClientNotificationService notificationService;

    public RequestService(
            ClientRequestRepository clientRequestRepository,
            RequestSubmissionRepository requestSubmissionRepository,
            ClientRepository clientRepository,
            AdminUserRepository adminUserRepository,
            TeamMemberRepository teamMemberRepository,
            DocumentRepository documentRepository,
            DocumentUploadService documentUploadService,
            EmailService emailService,
            ClientNotificationService notificationService) {

        this.clientRequestRepository = clientRequestRepository;
        this.requestSubmissionRepository = requestSubmissionRepository;
        this.clientRepository = clientRepository;
        this.adminUserRepository = adminUserRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.documentRepository = documentRepository;
        this.documentUploadService = documentUploadService;
        this.emailService = emailService;
        this.notificationService = notificationService;
    }

    // =========================================================
    // CREATE REQUEST - ASSOCIATE
    // =========================================================

    public RequestResponse createRequest(
            CreateRequestRequest request,
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Request details are required.");
        }

        if (request.getClientId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Client ID is required.");
        }

        Client client = clientRepository
                .findById(request.getClientId())
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Client not found."));

        verifyAssociateAssignment(client, associate);

        if (request.getTitle() == null
                || request.getTitle().isBlank()
                || request.getTitle().length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Title is required and cannot exceed 200 characters.");
        }

        if (request.getReportingMonth() == null
                || !request.getReportingMonth().matches("\\d{4}-\\d{2}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reporting month must use YYYY-MM format.");
        }

        try {
            YearMonth.parse(request.getReportingMonth());
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid reporting month.");
        }

        if (request.getDueDate() == null
                || !request.getDueDate().isAfter(Instant.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A future due date is required.");
        }

        if (request.getDescription() != null
                && request.getDescription().length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Description cannot exceed 1000 characters.");
        }

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(
                        authentication.getName(), "ASSOCIATE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Associate account not found."));

        ClientRequest clientRequest = new ClientRequest();

        clientRequest.setClient(client);
        clientRequest.setCreatedBy(admin);
        clientRequest.setTitle(request.getTitle().trim());
        clientRequest.setDescription(
                request.getDescription() == null
                        ? null
                        : request.getDescription().trim());
        clientRequest.setReportingMonth(
                request.getReportingMonth().trim());
        clientRequest.setDueDate(request.getDueDate());
        clientRequest.setStatus("OPEN");

        ClientRequest saved = clientRequestRepository.save(clientRequest);

        // Create an in-app notification for the new document request.
        notificationService.createNotification(
                client,
                "DOCUMENT_REQUEST",
                "New document request",
                "NettGuru needs your documents for \""
                        + saved.getTitle() + "\" ("
                        + saved.getReportingMonth() + ").",
                "REQUEST",
                saved.getId()
        );

        scheduleDocumentRequestEmail(saved);

        return mapRequest(saved);
    }

    // =========================================================
    // GET CLIENT REQUESTS - CLIENT
    // =========================================================

    @Transactional(readOnly = true)
    public List<RequestResponse> getClientRequests(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return clientRequestRepository
                .findByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(this::mapRequest)
                .toList();
    }

    // =========================================================
    // GET ASSOCIATE REQUESTS - ASSOCIATE
    // =========================================================

    @Transactional(readOnly = true)
    public List<RequestResponse> getAssociateRequests(
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        List<RequestResponse> responses = new ArrayList<>();

        for (Client client : clientRepository.findAll()) {

            if (client.isDeleted()) {
                continue;
            }

            if (!isAssignedToClient(client, associate)) {
                continue;
            }

            List<ClientRequest> requests =
                    clientRequestRepository
                            .findByClientIdOrderByCreatedAtDesc(
                                    client.getId());

            requests.stream()
                    .map(this::mapRequest)
                    .forEach(responses::add);
        }

        return responses;
    }

    // =========================================================
    // SUBMIT DOCUMENTS - CLIENT
    // =========================================================

    public List<RequestSubmissionResponse> submitRequestDocuments(
            Long requestId,
            List<MultipartFile> files,
            List<String> documentTypes,
            List<String> descriptions,
            String submissionNote,
            Authentication authentication) throws IOException {

        Client client = getAuthenticatedClient(authentication);

        if (submissionNote != null && submissionNote.length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Submission note cannot exceed 500 characters.");
        }

        ClientRequest clientRequest = clientRequestRepository
                .findByIdAndClientId(requestId, client.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found or access denied."));

        if ("COMPLETED".equalsIgnoreCase(clientRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This request has already been completed.");
        }

        List<DocumentUploadResponse> uploadedDocuments =
                documentUploadService.uploadRequestDocuments(
                        client,
                        clientRequest.getReportingMonth(),
                        submissionNote,
                        files,
                        documentTypes,
                        descriptions);

        List<RequestSubmissionResponse> responses = new ArrayList<>();

        for (DocumentUploadResponse uploaded : uploadedDocuments) {

            Document document = documentRepository
                    .findById(uploaded.getDocumentId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.INTERNAL_SERVER_ERROR,
                            "Uploaded document could not be retrieved."));

            RequestSubmission submission = new RequestSubmission();

            submission.setClientRequest(clientRequest);
            submission.setDocument(document);
            submission.setSubmissionNote(submissionNote);

            RequestSubmission saved =
                    requestSubmissionRepository.save(submission);

            responses.add(mapSubmission(saved));
        }

        clientRequest.setStatus("SUBMITTED");

        // The client has responded to the correction instructions.
        clientRequest.setReviewNote(null);

        clientRequestRepository.save(clientRequest);

        return responses;
    }

    // =========================================================
    // GET REQUEST SUBMISSION HISTORY - CLIENT
    // =========================================================

    @Transactional(readOnly = true)
    public List<RequestSubmissionResponse> getSubmissionHistory(
            Long requestId,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        clientRequestRepository
                .findByIdAndClientId(requestId, client.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found or access denied."));

        return requestSubmissionRepository
                .findByClientRequestIdOrderBySubmittedAtDesc(requestId)
                .stream()
                .map(this::mapSubmission)
                .toList();
    }

    // =========================================================
    // GET REQUEST SUBMISSION HISTORY - ASSOCIATE
    // =========================================================

    @Transactional(readOnly = true)
    public List<RequestSubmissionResponse> getAssociateSubmissionHistory(
            Long requestId,
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        ClientRequest clientRequest = clientRequestRepository
                .findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found."));

        verifyAssociateAssignment(
                clientRequest.getClient(),
                associate);

        return requestSubmissionRepository
                .findByClientRequestIdOrderBySubmittedAtDesc(requestId)
                .stream()
                .map(this::mapSubmission)
                .toList();
    }

    // =========================================================
    // ASSOCIATE - GET DOCUMENT FROM REQUEST SUBMISSION
    // =========================================================

    public Document getAssociateSubmissionDocument(
            Long requestId,
            Long submissionId,
            Authentication authentication) {

        // 1. Authenticate Associate
        TeamMember associate = getAuthenticatedAssociate(authentication);

        // 2. Retrieve request
        ClientRequest clientRequest = clientRequestRepository
                .findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found."));

        // 3. Verify Associate assignment
        verifyAssociateAssignment(
                clientRequest.getClient(),
                associate);

        // 4. Retrieve submission
        RequestSubmission submission = requestSubmissionRepository
                .findById(submissionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Submission not found."));

        // 5. Verify submission belongs to this request
        if (!Objects.equals(
                submission.getClientRequest().getId(),
                requestId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Submission not found for this request.");
        }

        // 6. Retrieve document
        Document document = submission.getDocument();

        // 7. Verify document belongs to the same client
        if (document.getUploadBatch() == null
                || document.getUploadBatch().getClient() == null
                || !Objects.equals(
                        document.getUploadBatch().getClient().getId(),
                        clientRequest.getClient().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Document does not belong to this client.");
        }

        return document;
    }

    // =========================================================
    // COMPLETE REQUEST - ASSOCIATE
    // =========================================================

    public RequestResponse completeRequest(
            Long requestId,
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        ClientRequest clientRequest = clientRequestRepository
                .findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found."));

        verifyAssociateAssignment(
                clientRequest.getClient(),
                associate);

        if (!"SUBMITTED".equalsIgnoreCase(clientRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only submitted requests can be completed.");
        }

        clientRequest.setStatus("COMPLETED");
        clientRequest.setReviewNote(null);

        return mapRequest(clientRequestRepository.save(clientRequest));
    }

    // =========================================================
    // UPDATE REQUEST STATUS / REQUEST CORRECTIONS - ASSOCIATE
    // =========================================================

    public RequestResponse updateRequestStatus(
            Long requestId,
            UpdateRequestStatusRequest request,
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        if (request == null || request.getStatus() == null
                || request.getStatus().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A request status is required.");
        }

        ClientRequest clientRequest = clientRequestRepository
                .findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Request not found."));

        verifyAssociateAssignment(
                clientRequest.getClient(),
                associate);

        if (!"SUBMITTED".equalsIgnoreCase(clientRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only submitted requests can be reviewed.");
        }

        String newStatus = request.getStatus().trim().toUpperCase();

        if ("COMPLETED".equals(newStatus)) {

            clientRequest.setStatus("COMPLETED");
            clientRequest.setReviewNote(null);

        } else if ("OPEN".equals(newStatus)) {

            String reviewNote = request.getReviewNote();

            if (reviewNote == null || reviewNote.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A correction note is required when returning a request.");
            }

            if (reviewNote.length() > 1000) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Correction note cannot exceed 1000 characters.");
            }

            clientRequest.setStatus("OPEN");
            clientRequest.setReviewNote(reviewNote.trim());

        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Status must be OPEN or COMPLETED.");
        }

        ClientRequest saved = clientRequestRepository.save(clientRequest);

        // Notify the client when the Associate requests corrections.
        if ("OPEN".equals(newStatus)) {

            notificationService.createNotification(
                    saved.getClient(),
                    "DOCUMENT_CORRECTION",
                    "Additional information required",
                    "Please review the correction request for \""
                            + saved.getTitle() + "\": "
                            + saved.getReviewNote(),
                    "REQUEST",
                    saved.getId()
            );

            scheduleRequestCorrectionEmail(saved);
        }

        return mapRequest(saved);
    }

    // =========================================================
    // SCHEDULE NEW DOCUMENT REQUEST EMAIL AFTER COMMIT
    // =========================================================

    private void scheduleDocumentRequestEmail(ClientRequest request) {

        Client client = request.getClient();

        if (!client.isDocumentRequestNotification()) {
            return;
        }

        String recipientEmail = client.getEmail();
        String recipientName = client.getFirstName();
        String requestTitle = request.getTitle();
        String reportingMonth = request.getReportingMonth();
        String description = request.getDescription();
        String dueDate = request.getDueDate() == null
                ? "Not specified"
                : request.getDueDate().toString();
        Long requestId = request.getId();

        if (recipientEmail == null || recipientEmail.isBlank()) {
            LOGGER.warning(
                    "Document-request email skipped because the client email "
                            + "is missing. Request ID: " + requestId);
            return;
        }

        Runnable sendEmail = () -> {
            try {
                emailService.sendDocumentRequestEmail(
                        recipientEmail,
                        recipientName,
                        requestTitle,
                        reportingMonth,
                        description,
                        dueDate);
            } catch (Exception exception) {
                LOGGER.log(
                        Level.SEVERE,
                        "Request was created, but the document-request email "
                                + "could not be sent. Request ID: " + requestId,
                        exception);
            }
        };

        scheduleEmailAfterCommit(sendEmail, requestId, "document-request");
    }

    // =========================================================
    // SCHEDULE CORRECTION EMAIL AFTER COMMIT
    // =========================================================

    private void scheduleRequestCorrectionEmail(ClientRequest request) {

        Client client = request.getClient();

        if (!client.isDocumentRequestNotification()) {
            return;
        }

        String recipientEmail = client.getEmail();
        String recipientName = client.getFirstName();
        String requestTitle = request.getTitle();
        String reportingMonth = request.getReportingMonth();
        String correctionNote = request.getReviewNote();
        String dueDate = request.getDueDate() == null
                ? "Not specified"
                : request.getDueDate().toString();
        Long requestId = request.getId();

        if (recipientEmail == null || recipientEmail.isBlank()) {
            LOGGER.warning(
                    "Correction email skipped because the client email "
                            + "is missing. Request ID: " + requestId);
            return;
        }

        Runnable sendEmail = () -> {
            try {
                emailService.sendRequestCorrectionEmail(
                        recipientEmail,
                        recipientName,
                        requestTitle,
                        reportingMonth,
                        correctionNote,
                        dueDate);
            } catch (Exception exception) {
                LOGGER.log(
                        Level.SEVERE,
                        "Request was returned for corrections, but the "
                                + "correction email could not be sent. "
                                + "Request ID: " + requestId,
                        exception);
            }
        };

        scheduleEmailAfterCommit(sendEmail, requestId, "correction");
    }

    // =========================================================
    // COMMON EMAIL SCHEDULER
    // =========================================================

    private void scheduleEmailAfterCommit(
            Runnable sendEmail,
            Long requestId,
            String emailType) {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            sendEmail.run();
                        }
                    });

        } else {
            LOGGER.warning(
                    "No active transaction synchronization for request "
                            + requestId
                            + ". The "
                            + emailType
                            + " email was not scheduled.");
        }
    }

    // =========================================================
    // AUTHENTICATED CLIENT
    // =========================================================

    private Client getAuthenticatedClient(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }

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
                .findByEmailIgnoreCaseAndRoleIgnoreCase(email, "CLIENT")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Client account not found."));

        if (!admin.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is disabled.");
        }

        return clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active client record not found."));
    }

    // =========================================================
    // AUTHENTICATED ASSOCIATE
    // =========================================================

    private TeamMember getAuthenticatedAssociate(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }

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
                        email, "ASSOCIATE")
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

        if (!"ASSOCIATE".equalsIgnoreCase(associate.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Team member does not have the Associate role.");
        }

        return associate;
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
                associate.getFirstName() + " " + associate.getLastName()
        ).trim();

        return matchesName(client.getPrimaryAssociate(), associateName)
                || matchesName(client.getBackupAssociate(), associateName);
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
    // MAP REQUEST RESPONSE
    // =========================================================

    private RequestResponse mapRequest(ClientRequest request) {

        RequestResponse response = new RequestResponse();

        response.setId(request.getId());
        response.setClientId(request.getClient().getId());
        response.setClientName(request.getClient().getDisplayName());
        response.setTitle(request.getTitle());
        response.setDescription(request.getDescription());
        response.setReportingMonth(request.getReportingMonth());
        response.setDueDate(request.getDueDate());
        response.setStatus(request.getStatus());
        response.setReviewNote(request.getReviewNote());

        AdminUser creator = request.getCreatedBy();

        response.setCreatedByName(creator.getEmail());
        response.setCreatedAt(request.getCreatedAt());

        boolean overdue =
                !"COMPLETED".equalsIgnoreCase(request.getStatus())
                && request.getDueDate() != null
                && request.getDueDate().isBefore(Instant.now());

        response.setOverdue(overdue);

        return response;
    }

    // =========================================================
    // MAP SUBMISSION RESPONSE
    // =========================================================

    private RequestSubmissionResponse mapSubmission(
            RequestSubmission submission) {

        RequestSubmissionResponse response =
                new RequestSubmissionResponse();

        response.setId(submission.getId());
        response.setRequestId(
                submission.getClientRequest().getId());
        response.setDocumentId(
                submission.getDocument().getId());
        response.setOriginalFilename(
                submission.getDocument().getOriginalFilename());
        response.setSubmissionNote(
                submission.getSubmissionNote());
        response.setSubmittedAt(
                submission.getSubmittedAt());

        return response;
    }
}
