
package com.nettguru.springapp.document.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.document.entity.DocumentStatusHistory;

public interface DocumentStatusHistoryRepository
        extends JpaRepository<DocumentStatusHistory, Long> {

    List<DocumentStatusHistory> findByDocumentIdOrderByChangedAtDesc(
            Long documentId
    );
}
