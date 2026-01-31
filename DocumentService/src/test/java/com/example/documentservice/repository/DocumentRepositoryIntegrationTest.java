package com.example.documentservice.repository;

import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
public class DocumentRepositoryIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private DocumentRepository documentRepository;

    private Document draftDocument;
    private Document submittedDocument;
    private Document approvedDocument;

    @BeforeEach
    void setUp() {

        entityManager.clear();

        draftDocument = Document.builder()
                .documentNumber("DOC-TEST-001")
                .author("Test Author 1")
                .title("Draft Test Document")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(2))
                .version(0)
                .build();

        submittedDocument = Document.builder()
                .documentNumber("DOC-TEST-002")
                .author("Test Author 2")
                .title("Submitted Test Document")
                .status(DocumentStatus.SUBMITTED)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusHours(12))
                .version(0)
                .build();

        approvedDocument = Document.builder()
                .documentNumber("DOC-TEST-003")
                .author("Test Author 1")
                .title("Approved Test Document")
                .status(DocumentStatus.APPROVED)
                .createdAt(LocalDateTime.now().minusHours(6))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .version(1)
                .build();

        entityManager.persist(draftDocument);
        entityManager.persist(submittedDocument);
        entityManager.persist(approvedDocument);
        entityManager.flush();
    }

    @Test
    void findByDocumentNumber_ExistingNumber_ReturnsDocument() {

        Optional<Document> found = documentRepository.findByDocumentNumber("DOC-TEST-001");

        assertTrue(found.isPresent());
        assertEquals(draftDocument.getId(), found.get().getId());
        assertEquals("DOC-TEST-001", found.get().getDocumentNumber());
    }

    @Test
    void findByDocumentNumber_NonExistingNumber_ReturnsEmpty() {

        Optional<Document> found = documentRepository.findByDocumentNumber("NON-EXISTENT");

        assertFalse(found.isPresent());
    }

    @Test
    void findByStatus_ReturnsCorrectDocuments() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Document> draftPage = documentRepository.findByStatus(DocumentStatus.DRAFT, pageable);
        Page<Document> submittedPage = documentRepository.findByStatus(DocumentStatus.SUBMITTED, pageable);
        Page<Document> approvedPage = documentRepository.findByStatus(DocumentStatus.APPROVED, pageable);

        assertEquals(1, draftPage.getTotalElements());
        assertEquals(1, submittedPage.getTotalElements());
        assertEquals(1, approvedPage.getTotalElements());

        assertEquals("DOC-TEST-001", draftPage.getContent().get(0).getDocumentNumber());
        assertEquals("DOC-TEST-002", submittedPage.getContent().get(0).getDocumentNumber());
        assertEquals("DOC-TEST-003", approvedPage.getContent().get(0).getDocumentNumber());
    }

    @Test
    void findByAuthor_ReturnsCorrectDocuments() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Document> author1Page = documentRepository.findByAuthor("Test Author 1", pageable);
        Page<Document> author2Page = documentRepository.findByAuthor("Test Author 2", pageable);

        assertEquals(2, author1Page.getTotalElements()); // Два документа у автора 1
        assertEquals(1, author2Page.getTotalElements()); // Один документ у автора 2
    }

    @Test
    void findDraftDocuments_ReturnsOnlyDraftDocuments() {

        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "createdAt"));

        List<Document> draftDocuments = documentRepository.findDraftDocuments(pageable);

        assertEquals(1, draftDocuments.size());
        assertEquals(DocumentStatus.DRAFT, draftDocuments.get(0).getStatus());
        assertEquals("DOC-TEST-001", draftDocuments.get(0).getDocumentNumber());
    }

    @Test
    void findSubmittedDocuments_ReturnsOnlySubmittedDocuments() {

        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "updatedAt"));

        List<Document> submittedDocuments = documentRepository.findSubmittedDocuments(pageable);

        assertEquals(1, submittedDocuments.size());
        assertEquals(DocumentStatus.SUBMITTED, submittedDocuments.get(0).getStatus());
        assertEquals("DOC-TEST-002", submittedDocuments.get(0).getDocumentNumber());
    }

    @Test
    void countByStatus_ReturnsCorrectCounts() {

        long draftCount = documentRepository.countByStatus(DocumentStatus.DRAFT);
        long submittedCount = documentRepository.countByStatus(DocumentStatus.SUBMITTED);
        long approvedCount = documentRepository.countByStatus(DocumentStatus.APPROVED);

        assertEquals(1, draftCount);
        assertEquals(1, submittedCount);
        assertEquals(1, approvedCount);
    }

    @Test
    void searchDocuments_WithStatusFilter_ReturnsFilteredResults() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Document> result = documentRepository.searchDocuments(
                DocumentStatus.DRAFT,
                null,
                null,
                null,
                true,
                pageable
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(DocumentStatus.DRAFT, result.getContent().get(0).getStatus());
    }

    @Test
    void searchDocuments_WithAuthorFilter_ReturnsFilteredResults() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Document> result = documentRepository.searchDocuments(
                null,
                "Test Author 1",
                null,
                null,
                true,
                pageable
        );

        assertEquals(2, result.getTotalElements());
        assertThat(result.getContent())
                .extracting(Document::getAuthor)
                .containsOnly("Test Author 1");
    }

    @Test
    void searchDocuments_WithDateRange_ReturnsFilteredResults() {

        LocalDateTime startDate = LocalDateTime.now().minusDays(3);
        LocalDateTime endDate = LocalDateTime.now().minusDays(1);
        Pageable pageable = PageRequest.of(0, 10);

        Page<Document> result = documentRepository.searchDocuments(
                null,
                null,
                startDate,
                endDate,
                true, // Фильтр по created_at
                pageable
        );


        assertEquals(2, result.getTotalElements());
        assertThat(result.getContent())
                .extracting(Document::getDocumentNumber)
                .contains("DOC-TEST-001", "DOC-TEST-002");
    }

    @Test
    void searchDocuments_WithAllFilters_ReturnsCorrectResults() {

        LocalDateTime startDate = LocalDateTime.now().minusDays(3);
        LocalDateTime endDate = LocalDateTime.now();
        Pageable pageable = PageRequest.of(0, 10);

        Page<Document> result = documentRepository.searchDocuments(
                DocumentStatus.DRAFT,
                "Test Author 1",
                startDate,
                endDate,
                true,
                pageable
        );

        assertEquals(1, result.getTotalElements());
        Document found = result.getContent().get(0);
        assertEquals("DOC-TEST-001", found.getDocumentNumber());
        assertEquals(DocumentStatus.DRAFT, found.getStatus());
        assertEquals("Test Author 1", found.getAuthor());
    }

    @Test
    void searchDocuments_WithPagination_ReturnsCorrectPage() {

        for (int i = 4; i <= 15; i++) {
            Document doc = Document.builder()
                    .documentNumber("DOC-TEST-" + String.format("%03d", i))
                    .author("Batch Author")
                    .title("Batch Document " + i)
                    .status(DocumentStatus.DRAFT)
                    .createdAt(LocalDateTime.now().minusHours(i))
                    .updatedAt(LocalDateTime.now().minusHours(i))
                    .version(0)
                    .build();
            entityManager.persist(doc);
        }
        entityManager.flush();

        Pageable firstPage = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        Pageable secondPage = PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Document> firstPageResult = documentRepository.searchDocuments(
                DocumentStatus.DRAFT,
                null,
                null,
                null,
                true,
                firstPage
        );

        Page<Document> secondPageResult = documentRepository.searchDocuments(
                DocumentStatus.DRAFT,
                null,
                null,
                null,
                true,
                secondPage
        );


        assertEquals(5, firstPageResult.getContent().size());
        assertEquals(5, secondPageResult.getContent().size());

        assertThat(firstPageResult.getContent())
                .extracting(Document::getDocumentNumber)
                .doesNotContainAnyElementsOf(
                        secondPageResult.getContent().stream()
                                .map(Document::getDocumentNumber)
                                .toList()
                );
    }
}
