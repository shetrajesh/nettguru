
package com.nettguru.springapp.document.dto;

import java.time.Instant;

public class DocumentUploadResponse {

    private Long documentId;
    private Long uploadBatchId;
    private String originalFilename;
    private String documentType;
    private String documentDescription;
    private String reportingMonth;
    private Long fileSize;
    private String contentType;
    private String status;
    private String rejectionReason;
    private Instant uploadedAt;

    public DocumentUploadResponse() {
    }

    public DocumentUploadResponse(
            Long documentId,
            Long uploadBatchId,
            String originalFilename,
            String documentType,
            String documentDescription,
            String reportingMonth,
            Long fileSize,
            String contentType,
            String status,
            String rejectionReason,
            Instant uploadedAt) {

        this.documentId = documentId;
        this.uploadBatchId = uploadBatchId;
        this.originalFilename = originalFilename;
        this.documentType = documentType;
        this.documentDescription = documentDescription;
        this.reportingMonth = reportingMonth;
        this.fileSize = fileSize;
        this.contentType = contentType;
        this.status = status;
        this.rejectionReason = rejectionReason;
        this.uploadedAt = uploadedAt;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public void setDocumentId(Long documentId) {
        this.documentId = documentId;
    }

    public Long getUploadBatchId() {
        return uploadBatchId;
    }

    public void setUploadBatchId(Long uploadBatchId) {
        this.uploadBatchId = uploadBatchId;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getDocumentType() {
        return documentType;
    }

    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    public String getDocumentDescription() {
        return documentDescription;
    }

    public void setDocumentDescription(String documentDescription) {
        this.documentDescription = documentDescription;
    }

    public String getReportingMonth() {
        return reportingMonth;
    }

    public void setReportingMonth(String reportingMonth) {
        this.reportingMonth = reportingMonth;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(Instant uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
}
