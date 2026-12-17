package com.nettguru.springapp.request.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.document.entity.Document;
import com.nettguru.springapp.document.storage.DocumentStorageService;
import com.nettguru.springapp.request.dto.CreateRequestRequest;
import com.nettguru.springapp.request.dto.RequestResponse;
import com.nettguru.springapp.request.dto.RequestSubmissionResponse;
import com.nettguru.springapp.request.dto.UpdateRequestStatusRequest;
import com.nettguru.springapp.request.service.RequestService;

@RestController
@RequestMapping("/api")
public class RequestController {

    private final RequestService requestService;
    private final DocumentStorageService documentStorageService;

    public RequestController(
            RequestService requestService,
            DocumentStorageService documentStorageService) {

        this.requestService = requestService;
        this.documentStorageService = documentStorageService;
    }

    // =========================================================
    // ASSOCIATE - CREATE REQUEST
    // POST /api/associate/requests
    // =========================================================

    @PostMapping("/associate/requests")
    public RequestResponse createRequest(
            @RequestBody CreateRequestRequest request,
            Authentication authentication) {

        return requestService.createRequest(
                request,
                authentication
        );
    }

    // =========================================================
    // ASSOCIATE - GET ASSIGNED CLIENT REQUESTS
    // GET /api/associate/requests
    // =========================================================

    @GetMapping("/associate/requests")
    public List<RequestResponse> getAssociateRequests(
            Authentication authentication) {

        return requestService.getAssociateRequests(authentication);
    }

    // =========================================================
    // ASSOCIATE - COMPLETE REQUEST
    // PATCH /api/associate/requests/{id}/complete
    // =========================================================

    @PatchMapping("/associate/requests/{id}/complete")
    public RequestResponse completeRequest(
            @PathVariable Long id,
            Authentication authentication) {

        return requestService.completeRequest(
                id,
                authentication
        );
    }

    // =========================================================
    // ASSOCIATE - UPDATE STATUS / REQUEST CORRECTIONS
    // PATCH /api/associate/requests/{id}/status
    // =========================================================

    @PatchMapping("/associate/requests/{id}/status")
    public RequestResponse updateRequestStatus(
            @PathVariable Long id,
            @RequestBody UpdateRequestStatusRequest request,
            Authentication authentication) {

        return requestService.updateRequestStatus(
                id,
                request,
                authentication
        );
    }

    // =========================================================
    // ASSOCIATE - GET SUBMISSION HISTORY
    // GET /api/associate/requests/{id}/submissions
    // =========================================================

    @GetMapping("/associate/requests/{id}/submissions")
    public List<RequestSubmissionResponse> getAssociateSubmissionHistory(
            @PathVariable Long id,
            Authentication authentication) {

        return requestService.getAssociateSubmissionHistory(
                id,
                authentication
        );
    }

    // =========================================================
    // ASSOCIATE - VIEW SUBMITTED DOCUMENT
    // GET /api/associate/requests/{requestId}/submissions/
    //     {submissionId}/content
    // =========================================================

    @GetMapping(
            "/associate/requests/{requestId}/submissions/{submissionId}/content"
    )
    public ResponseEntity<Resource> viewSubmittedDocument(
            @PathVariable Long requestId,
            @PathVariable Long submissionId,
            Authentication authentication) {

        return getAssociateDocumentResponse(
                requestId,
                submissionId,
                authentication,
                false
        );
    }

    // =========================================================
    // ASSOCIATE - DOWNLOAD SUBMITTED DOCUMENT
    // GET /api/associate/requests/{requestId}/submissions/
    //     {submissionId}/download
    // =========================================================

    @GetMapping(
            "/associate/requests/{requestId}/submissions/{submissionId}/download"
    )
    public ResponseEntity<Resource> downloadSubmittedDocument(
            @PathVariable Long requestId,
            @PathVariable Long submissionId,
            Authentication authentication) {

        return getAssociateDocumentResponse(
                requestId,
                submissionId,
                authentication,
                true
        );
    }

    // =========================================================
    // ASSOCIATE - DOCUMENT RESPONSE
    // =========================================================

    private ResponseEntity<Resource> getAssociateDocumentResponse(
            Long requestId,
            Long submissionId,
            Authentication authentication,
            boolean attachment) {

        try {

            // Verify Associate access and retrieve document.
            Document document =
                    requestService.getAssociateSubmissionDocument(
                            requestId,
                            submissionId,
                            authentication
                    );

            // Load actual file from existing private storage.
            Resource resource =
                    documentStorageService.loadFile(
                            document.getStoragePath()
                    );

            // Determine content type.
            MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;

            if (document.getContentType() != null
                    && !document.getContentType().isBlank()) {

                try {
                    mediaType = MediaType.parseMediaType(
                            document.getContentType()
                    );
                } catch (Exception ignored) {
                    mediaType = MediaType.APPLICATION_OCTET_STREAM;
                }
            }

            // Set inline or attachment disposition.
            ContentDisposition disposition = attachment
                    ? ContentDisposition.attachment()
                            .filename(document.getOriginalFilename())
                            .build()
                    : ContentDisposition.inline()
                            .filename(document.getOriginalFilename())
                            .build();

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(
                            HttpHeaders.CONTENT_DISPOSITION,
                            disposition.toString()
                    )
                    .body(resource);

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve submitted document."
            );
        }
    }

    // =========================================================
    // CLIENT - GET OWN REQUESTS
    // GET /api/client/requests
    // =========================================================

    @GetMapping("/client/requests")
    public List<RequestResponse> getClientRequests(
            Authentication authentication) {

        return requestService.getClientRequests(authentication);
    }

    // =========================================================
    // CLIENT - SUBMIT MULTIPLE DOCUMENTS
    // POST /api/client/requests/{id}/submit
    // Content-Type: multipart/form-data
    // =========================================================

    @PostMapping(
            value = "/client/requests/{id}/submit",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public List<RequestSubmissionResponse> submitRequestDocuments(
            @PathVariable Long id,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam("documentTypes") List<String> documentTypes,
            @RequestParam("descriptions") List<String> descriptions,
            @RequestParam(value = "submissionNote", required = false)
                    String submissionNote,
            Authentication authentication) throws IOException {

        return requestService.submitRequestDocuments(
                id,
                files,
                documentTypes,
                descriptions,
                submissionNote,
                authentication
        );
    }

    // =========================================================
    // CLIENT - GET SUBMISSION HISTORY
    // GET /api/client/requests/{id}/submissions
    // =========================================================

    @GetMapping("/client/requests/{id}/submissions")
    public List<RequestSubmissionResponse> getSubmissionHistory(
            @PathVariable Long id,
            Authentication authentication) {

        return requestService.getSubmissionHistory(
                id,
                authentication
        );
    }
}