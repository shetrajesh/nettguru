
package com.nettguru.springapp.document.service;

import java.io.IOException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.core.io.Resource;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.nettguru.springapp.document.dto.DocumentUploadRequest;
import com.nettguru.springapp.document.dto.DocumentUploadResponse;
import com.nettguru.springapp.document.entity.Document;
import com.nettguru.springapp.document.entity.DocumentStatusHistory;
import com.nettguru.springapp.document.entity.UploadBatch;
import com.nettguru.springapp.document.repository.DocumentRepository;
import com.nettguru.springapp.document.repository.DocumentStatusHistoryRepository;
import com.nettguru.springapp.document.repository.UploadBatchRepository;
import com.nettguru.springapp.document.storage.DocumentStorageService;
import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;

@Service
public class DocumentUploadService {

    private static final long MAX_FILE_SIZE = 15L * 1024 * 1024;
    private static final int MAX_FILES = 20;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "Bank Statement",
            "Sales Report",
            "Purchase Report",
            "Payroll",
            "Tax Document",
            "Other"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "jpg", "jpeg", "png", "csv", "xls", "xlsx"
    );

    private final AdminUserRepository adminUserRepository;
    private final ClientRepository clientRepository;
    private final UploadBatchRepository uploadBatchRepository;
    private final DocumentRepository documentRepository;
    private final DocumentStatusHistoryRepository documentStatusHistoryRepository;
    private final DocumentStorageService documentStorageService;

    public DocumentUploadService(
            AdminUserRepository adminUserRepository,
            ClientRepository clientRepository,
            UploadBatchRepository uploadBatchRepository,
            DocumentRepository documentRepository,
            DocumentStatusHistoryRepository documentStatusHistoryRepository,
            DocumentStorageService documentStorageService) {

        this.adminUserRepository = adminUserRepository;
        this.clientRepository = clientRepository;
        this.uploadBatchRepository = uploadBatchRepository;
        this.documentRepository = documentRepository;
        this.documentStatusHistoryRepository = documentStatusHistoryRepository;
        this.documentStorageService = documentStorageService;
    }

    // =========================================================
    // UPLOAD DOCUMENTS
    // =========================================================

    @Transactional(rollbackFor = Exception.class)
    public List<DocumentUploadResponse> uploadDocuments(
            DocumentUploadRequest request,
            List<MultipartFile> files,
            List<String> documentTypes,
            List<String> descriptions,
            Authentication authentication) throws IOException {

        Client client = getAuthenticatedClient(authentication);

        if (request == null || request.getReportingMonth() == null) {
            throw new IllegalArgumentException(
                    "Reporting month is required.");
        }

        String reportingMonth = request.getReportingMonth().trim();

        try {
            if (!reportingMonth.matches("\\d{4}-\\d{2}")) {
                throw new IllegalArgumentException();
            }

            YearMonth.parse(reportingMonth);

        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "Reporting month must use YYYY-MM format.");
        }

        if (request.getNoteForTeam() != null
                && request.getNoteForTeam().length() > 500) {
            throw new IllegalArgumentException(
                    "Team note cannot exceed 500 characters.");
        }

        validateFiles(files, documentTypes, descriptions);

        return saveDocuments(
                client,
                reportingMonth,
                request.getNoteForTeam(),
                files,
                documentTypes,
                descriptions
        );
    }

    // =========================================================
    // UPLOAD DOCUMENTS FOR A CLIENT REQUEST
    // =========================================================

    @Transactional(rollbackFor = Exception.class)
    public List<DocumentUploadResponse> uploadRequestDocuments(
            Client client,
            String reportingMonth,
            String noteForTeam,
            List<MultipartFile> files,
            List<String> documentTypes,
            List<String> descriptions) throws IOException {

        if (client == null || client.getId() == null) {
            throw new IllegalArgumentException(
                    "A valid client is required.");
        }

        if (reportingMonth == null) {
            throw new IllegalArgumentException(
                    "Reporting month is required.");
        }

        reportingMonth = reportingMonth.trim();

        try {
            if (!reportingMonth.matches("\\d{4}-\\d{2}")) {
                throw new IllegalArgumentException();
            }

            YearMonth.parse(reportingMonth);

        } catch (Exception ex) {
            throw new IllegalArgumentException(
                    "Reporting month must use YYYY-MM format.");
        }

        if (noteForTeam != null && noteForTeam.length() > 500) {
            throw new IllegalArgumentException(
                    "Team note cannot exceed 500 characters.");
        }

        validateFiles(files, documentTypes, descriptions);

        return saveDocuments(
                client,
                reportingMonth,
                noteForTeam,
                files,
                documentTypes,
                descriptions
        );
    }

    // =========================================================
    // VALIDATE UPLOADED FILES
    // =========================================================

    private void validateFiles(
            List<MultipartFile> files,
            List<String> documentTypes,
            List<String> descriptions) {

        if (files == null || files.isEmpty() || files.size() > MAX_FILES) {
            throw new IllegalArgumentException(
                    "Upload between 1 and 20 files.");
        }

        if (documentTypes == null
                || documentTypes.size() != files.size()) {
            throw new IllegalArgumentException(
                    "Every file must have a document type.");
        }

        if (descriptions == null) {
            throw new IllegalArgumentException(
                    "Document descriptions are required.");
        }

        if (descriptions.size() != files.size()) {
            throw new IllegalArgumentException(
                    "Document descriptions must match the file count.");
        }

        // Validate every file before storing any file.
        for (int i = 0; i < files.size(); i++) {

            MultipartFile file = files.get(i);

            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException(
                        "Empty files cannot be uploaded.");
            }

            if (file.getSize() > MAX_FILE_SIZE) {
                throw new IllegalArgumentException(
                        "Each file must be 15 MB or smaller.");
            }

            String originalFilename = file.getOriginalFilename();

            if (originalFilename == null
                    || originalFilename.isBlank()
                    || !originalFilename.contains(".")) {
                throw new IllegalArgumentException(
                        "Every file must have a valid filename.");
            }

            String extension = originalFilename
                    .substring(originalFilename.lastIndexOf('.') + 1)
                    .toLowerCase();

            if (!ALLOWED_EXTENSIONS.contains(extension)) {
                throw new IllegalArgumentException(
                        "Unsupported file extension: " + extension);
            }

            String documentType = documentTypes.get(i);

            if (documentType == null
                    || !ALLOWED_TYPES.contains(documentType)) {
                throw new IllegalArgumentException(
                        "Invalid document type.");
            }

            String description = descriptions.get(i);

            if ("Other".equals(documentType)
                    && (description == null || description.isBlank())) {
                throw new IllegalArgumentException(
                        "Description is required for Other documents.");
            }

            if (description != null && description.length() > 255) {
                throw new IllegalArgumentException(
                        "Document description cannot exceed 255 characters.");
            }
        }
    }

    // =========================================================
    // SAVE DOCUMENTS
    // =========================================================

    private List<DocumentUploadResponse> saveDocuments(
            Client client,
            String reportingMonth,
            String noteForTeam,
            List<MultipartFile> files,
            List<String> documentTypes,
            List<String> descriptions) throws IOException {

        // Create one upload batch for all files.
        UploadBatch batch = new UploadBatch();

        batch.setClient(client);
        batch.setClientName(client.getDisplayName());
        batch.setClientEmail(client.getEmail());
        batch.setReportingMonth(reportingMonth);
        batch.setNoteForTeam(noteForTeam);

        batch = uploadBatchRepository.save(batch);

        List<Document> savedDocuments = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {

            MultipartFile file = files.get(i);

            String storagePath = documentStorageService.storeFile(
                    client.getId(),
                    reportingMonth,
                    batch.getId(),
                    file
            );

            Document document = new Document();

            document.setUploadBatch(batch);
            document.setOriginalFilename(file.getOriginalFilename());

            document.setStoredFilename(
                    storagePath.substring(
                            Math.max(
                                    storagePath.lastIndexOf('/'),
                                    storagePath.lastIndexOf('\\')
                            ) + 1
                    )
            );

            document.setDocumentType(documentTypes.get(i));
            document.setDocumentDescription(descriptions.get(i));
            document.setStoragePath(storagePath);
            document.setFileSize(file.getSize());

            document.setContentType(
                    file.getContentType() != null
                            ? file.getContentType()
                            : "application/octet-stream"
            );

            document.setStatus("PENDING");

            savedDocuments.add(document);
        }

        savedDocuments = documentRepository.saveAll(savedDocuments);

        return toResponses(savedDocuments);
    }

    // =========================================================
    // GET CLIENT DOCUMENTS
    // =========================================================

    @Transactional(readOnly = true)
    public List<DocumentUploadResponse> getClientDocuments(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return toResponses(
                documentRepository
                        .findByUploadBatchClientIdOrderByUploadedAtDesc(
                                client.getId()
                        )
        );
    }

    // =========================================================
    // DOWNLOAD CLIENT DOCUMENT
    // =========================================================

    @Transactional(readOnly = true)
    public Resource downloadClientDocument(
            Long documentId,
            Authentication authentication) throws IOException {

        Client client = getAuthenticatedClient(authentication);

        Document document = documentRepository
                .findByIdAndUploadBatchClientId(
                        documentId,
                        client.getId()
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Document not found or access denied."
                        ));

        return documentStorageService.loadFile(
                document.getStoragePath()
        );
    }

    // =========================================================
    // GET AUTHENTICATED CLIENT ID
    // =========================================================

    @Transactional(readOnly = true)
    public Long getAuthenticatedClientId(
            Authentication authentication) {

        return getAuthenticatedClient(authentication).getId();
    }

    // =========================================================
    // AUTHENTICATED CLIENT VALIDATION
    // =========================================================

    private Client getAuthenticatedClient(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new IllegalArgumentException(
                    "Authentication is required.");
        }

        boolean isClient = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_CLIENT"));

        if (!isClient) {
            throw new IllegalArgumentException(
                    "Only Client accounts can access documents.");
        }

        String email = authentication.getName();

        AdminUser adminUser = adminUserRepository
                .findByEmailIgnoreCaseAndRoleIgnoreCase(email, "CLIENT")
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Client account not found."));

        if (!adminUser.isEnabled()) {
            throw new IllegalArgumentException(
                    "Your account is disabled.");
        }

        return clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Active Client record not found."));
    }

    // =========================================================
    // CONVERT DOCUMENT ENTITIES INTO API RESPONSES
    // =========================================================

    private List<DocumentUploadResponse> toResponses(
            List<Document> documents) {

        List<DocumentUploadResponse> responses = new ArrayList<>();

        for (Document document : documents) {

            UploadBatch batch = document.getUploadBatch();

            String rejectionReason = null;

            if ("REJECTED".equalsIgnoreCase(document.getStatus())) {

                List<DocumentStatusHistory> history =
                        documentStatusHistoryRepository
                                .findByDocumentIdOrderByChangedAtDesc(
                                        document.getId()
                                );

                rejectionReason = history.stream()
                        .filter(item ->
                                "REJECTED".equalsIgnoreCase(
                                        item.getNewStatus()))
                        .map(DocumentStatusHistory::getRejectionReason)
                        .filter(reason ->
                                reason != null && !reason.isBlank())
                        .findFirst()
                        .orElse(null);
            }

            responses.add(new DocumentUploadResponse(
                    document.getId(),
                    batch.getId(),
                    document.getOriginalFilename(),
                    document.getDocumentType(),
                    document.getDocumentDescription(),
                    batch.getReportingMonth(),
                    document.getFileSize(),
                    document.getContentType(),
                    document.getStatus(),
                    rejectionReason,
                    document.getUploadedAt()
            ));
        }

        return responses;
    }
}
