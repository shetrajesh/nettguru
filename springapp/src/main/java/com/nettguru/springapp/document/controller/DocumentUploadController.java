
package com.nettguru.springapp.document.controller;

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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.document.dto.DocumentUploadRequest;
import com.nettguru.springapp.document.dto.DocumentUploadResponse;
import com.nettguru.springapp.document.entity.Document;
import com.nettguru.springapp.document.repository.DocumentRepository;
import com.nettguru.springapp.document.service.DocumentUploadService;

@RestController
@RequestMapping("/api/client/documents")
public class DocumentUploadController {

    private final DocumentUploadService documentUploadService;
    private final DocumentRepository documentRepository;

    public DocumentUploadController(
            DocumentUploadService documentUploadService,
            DocumentRepository documentRepository) {

        this.documentUploadService = documentUploadService;
        this.documentRepository = documentRepository;
    }

    @GetMapping
    public List<DocumentUploadResponse> getClientDocuments(
            Authentication authentication) {

        try {
            return documentUploadService.getClientDocuments(authentication);

        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    // View document in browser.
    @GetMapping("/{documentId}/content")
    public ResponseEntity<Resource> viewDocument(
            @PathVariable Long documentId,
            Authentication authentication) {

        return getDocumentResponse(documentId, authentication, false);
    }

    // Download document as an attachment.
    @GetMapping("/{documentId}/download")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long documentId,
            Authentication authentication) {

        return getDocumentResponse(documentId, authentication, true);
    }

    private ResponseEntity<Resource> getDocumentResponse(
            Long documentId,
            Authentication authentication,
            boolean attachment) {

        try {
            Resource resource =
                    documentUploadService.downloadClientDocument(
                            documentId, authentication);

            Long clientId =
                    documentUploadService.getAuthenticatedClientId(
                            authentication);

            Document document = documentRepository
                    .findByIdAndUploadBatchClientId(documentId, clientId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Document not found."));

            MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;

            if (document.getContentType() != null
                    && !document.getContentType().isBlank()) {
                try {
                    mediaType = MediaType.parseMediaType(
                            document.getContentType());
                } catch (Exception ignored) {
                    mediaType = MediaType.APPLICATION_OCTET_STREAM;
                }
            }

            ContentDisposition disposition = attachment
                    ? ContentDisposition.attachment()
                            .filename(document.getOriginalFilename()).build()
                    : ContentDisposition.inline()
                            .filename(document.getOriginalFilename()).build();

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            disposition.toString())
                    .body(resource);

        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, ex.getMessage());

        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve document.");
        }
    }

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public List<DocumentUploadResponse> uploadDocuments(
            @RequestParam("reportingMonth") String reportingMonth,
            @RequestParam(value = "noteForTeam", required = false)
                    String noteForTeam,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam("documentTypes") List<String> documentTypes,
            @RequestParam(value = "descriptions", required = false)
                    List<String> descriptions,
            Authentication authentication) {

        DocumentUploadRequest request =
                new DocumentUploadRequest(reportingMonth, noteForTeam);

        try {
            return documentUploadService.uploadDocuments(
                    request, files, documentTypes,
                    descriptions, authentication);

        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage());

        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to store uploaded documents.");
        }
    }
}
