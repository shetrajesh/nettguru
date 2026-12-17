
package com.nettguru.springapp.document.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.document.entity.Document;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

        List<Document> findByUploadBatchIdOrderByUploadedAtDesc(Long batchId);

        Optional<Document> findByIdAndUploadBatchClientId(
                Long documentId,
                Long clientId
        );

        List<Document> findByUploadBatchClientIdOrderByUploadedAtDesc(
                Long clientId
        );

        List<Document> findByStatusOrderByUploadedAtDesc(String status);
}
