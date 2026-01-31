package com.example.documentservice.repository;

import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface DocumentRepositoryCustom {
    Page<Document> searchDocuments(
            DocumentStatus status,
            String author,
            LocalDateTime startDate,
            LocalDateTime endDate,
            boolean filterByCreationDate,
            Pageable pageable);
}
