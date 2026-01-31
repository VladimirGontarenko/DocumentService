package com.example.documentservice.repository;

import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import javax.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long>, DocumentRepositoryCustom {

    Optional<Document> findByDocumentNumber(String documentNumber);

    Page<Document> findByStatus(DocumentStatus status, Pageable pageable);

    Page<Document> findByAuthor(String author, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Document d WHERE d.id = :id")
    Optional<Document> findByIdWithLock(@Param("id") Long id);

    @Query("SELECT d FROM Document d WHERE d.status = 'DRAFT' ORDER BY d.createdAt ASC")
    List<Document> findDraftDocuments(Pageable pageable);

    @Query("SELECT d FROM Document d WHERE d.status = 'SUBMITTED' ORDER BY d.updatedAt ASC")
    List<Document> findSubmittedDocuments(Pageable pageable);

    @Query("SELECT COUNT(d) FROM Document d WHERE d.status = :status")
    long countByStatus(@Param("status") DocumentStatus status);
}
