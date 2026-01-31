package com.example.documentservice.service;

import com.example.documentservice.dto.request.BatchApproveRequest;
import com.example.documentservice.dto.request.BatchOperationRequest;
import com.example.documentservice.dto.request.CreateDocumentRequest;
import com.example.documentservice.dto.request.SearchDocumentRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.dto.response.DocumentResponse;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.enums.OperationResult;
import com.example.documentservice.exception.DocumentNotFoundException;
import com.example.documentservice.exception.InvalidStatusTransitionException;
import com.example.documentservice.exception.RegistryException;
import com.example.documentservice.repository.DocumentRepository;
import com.example.documentservice.service.impl.DocumentServiceImpl;
import com.example.documentservice.util.DocumentNumberGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentHistoryService historyService;

    @Mock
    private ApprovalRegistryService registryService;

    @Mock
    private DocumentNumberGenerator numberGenerator;

    @InjectMocks
    private DocumentServiceImpl documentService;

    private Document draftDocument;
    private Document submittedDocument;
    private Document approvedDocument;

    @BeforeEach
    void setUp() {
        draftDocument = Document.builder()
                .id(1L)
                .documentNumber("DOC-20240101-000001")
                .author("John Doe")
                .title("Test Draft Document")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .version(0)
                .build();

        submittedDocument = Document.builder()
                .id(2L)
                .documentNumber("DOC-20240101-000002")
                .author("Jane Smith")
                .title("Test Submitted Document")
                .status(DocumentStatus.SUBMITTED)
                .createdAt(LocalDateTime.now().minusHours(12))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .version(0)
                .build();

        approvedDocument = Document.builder()
                .id(3L)
                .documentNumber("DOC-20240101-000003")
                .author("Bob Johnson")
                .title("Test Approved Document")
                .status(DocumentStatus.APPROVED)
                .createdAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusMinutes(30))
                .version(1)
                .build();
    }

    @Test
    void createDocument_ValidRequest_ReturnsCreatedDocument() {
        CreateDocumentRequest request = CreateDocumentRequest.builder()
                .author("Test Author")
                .title("Test Document Title")
                .build();

        when(numberGenerator.generate()).thenReturn("DOC-20240101-000999");
        when(documentRepository.save(any(Document.class))).thenReturn(draftDocument);

        DocumentResponse result = documentService.createDocument(request, "test-initiator");

        assertNotNull(result);
        assertEquals("John Doe", result.getAuthor());
        assertEquals("Test Draft Document", result.getTitle());
        assertEquals(DocumentStatus.DRAFT, result.getStatus());

        verify(documentRepository).save(any(Document.class));
        verify(historyService).createHistoryEntry(any(), eq("test-initiator"), any(), any());
        verify(numberGenerator).generate();
    }

    @Test
    void getDocument_ExistingDocumentId_ReturnsDocument() {
        when(documentRepository.findById(1L)).thenReturn(Optional.of(draftDocument));

        DocumentResponse result = documentService.getDocument(1L, false);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("DOC-20240101-000001", result.getDocumentNumber());
        assertEquals("John Doe", result.getAuthor());
        assertEquals("Test Draft Document", result.getTitle());
        assertEquals(DocumentStatus.DRAFT, result.getStatus());
    }

    @Test
    void getDocument_NonExistingDocumentId_ThrowsDocumentNotFoundException() {
        when(documentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(DocumentNotFoundException.class,
                () -> documentService.getDocument(999L, false));
    }

    @Test
    void getDocument_WithHistory_ReturnsDocumentWithHistory() {
        when(documentRepository.findById(1L)).thenReturn(Optional.of(draftDocument));

        DocumentResponse result = documentService.getDocument(1L, true);

        assertNotNull(result);
        assertEquals(1L, result.getId());
    }

    @Test
    void submitDocument_DraftDocument_SuccessfullySubmits() {
        when(documentRepository.findByIdWithLock(1L)).thenReturn(Optional.of(draftDocument));
        when(documentRepository.save(any(Document.class))).thenReturn(draftDocument);

        documentService.submitDocument(1L, "test-user", "Test submission comment");

        assertEquals(DocumentStatus.SUBMITTED, draftDocument.getStatus());
        verify(documentRepository).save(draftDocument);
        verify(historyService).createHistoryEntry(
                eq(draftDocument),
                eq("test-user"),
                any(),
                eq("Test submission comment")
        );
    }

    @Test
    void submitDocument_NonDraftDocument_ThrowsInvalidStatusTransitionException() {
        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));

        assertThrows(InvalidStatusTransitionException.class,
                () -> documentService.submitDocument(2L, "test-user", "Comment"));
    }

    @Test
    void submitDocument_NonExistingDocument_ThrowsDocumentNotFoundException() {
        when(documentRepository.findByIdWithLock(999L)).thenReturn(Optional.empty());

        assertThrows(DocumentNotFoundException.class,
                () -> documentService.submitDocument(999L, "test-user", "Comment"));
    }

    @Test
    void approveDocument_SubmittedDocument_SuccessfullyApproves() {
        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));
        when(documentRepository.save(any(Document.class))).thenReturn(submittedDocument);

        documentService.approveDocument(2L, "approver-user", "Approval comment");

        assertEquals(DocumentStatus.APPROVED, submittedDocument.getStatus());
        verify(documentRepository).save(submittedDocument);
        verify(historyService).createHistoryEntry(
                eq(submittedDocument),
                eq("approver-user"),
                any(),
                eq("Approval comment")
        );
        verify(registryService).createRegistryEntry(eq(submittedDocument), eq("approver-user"));
    }

    @Test
    void approveDocument_WithRegistryFailure_RollsBack() {
        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));
        when(documentRepository.save(any(Document.class))).thenReturn(submittedDocument);
        doThrow(new RegistryException("Database error"))
                .when(registryService).createRegistryEntry(any(), any());

        assertThrows(RegistryException.class,
                () -> documentService.approveDocument(2L, "approver-user", "Comment"));

        assertEquals(DocumentStatus.SUBMITTED, submittedDocument.getStatus());
        verify(documentRepository).save(submittedDocument);
        verify(registryService).createRegistryEntry(any(), any());
    }

    @Test
    void approveDocument_NonSubmittedDocument_ThrowsInvalidStatusTransitionException() {
        when(documentRepository.findByIdWithLock(1L)).thenReturn(Optional.of(draftDocument));

        assertThrows(InvalidStatusTransitionException.class,
                () -> documentService.approveDocument(1L, "approver-user", "Comment"));
    }

    @Test
    void submitDocuments_BatchOperation_ReturnsCorrectResults() {
        BatchOperationRequest request = BatchOperationRequest.builder()
                .documentIds(Arrays.asList(1L, 2L, 3L))
                .build();

        when(documentRepository.findByIdWithLock(1L)).thenReturn(Optional.of(draftDocument));
        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));
        when(documentRepository.findByIdWithLock(3L)).thenReturn(Optional.empty());
        when(documentRepository.save(any(Document.class))).thenReturn(draftDocument);

        BatchOperationResult result = documentService.submitDocuments(request, "batch-user");

        assertNotNull(result);
        assertEquals(3, result.getTotal());
        assertEquals(1, result.getSuccessCount());
        assertEquals(2, result.getFailedCount());

        assertEquals(OperationResult.SUCCESS, result.getResults().get(1L).getResult());
        assertEquals(OperationResult.CONFLICT, result.getResults().get(2L).getResult());
        assertEquals(OperationResult.NOT_FOUND, result.getResults().get(3L).getResult());
    }

    @Test
    void approveDocuments_BatchOperation_WithRegistryErrors_ReturnsPartialResults() {
        Document draftDocument2 = Document.builder()
                .id(4L)
                .documentNumber("DOC-20240101-000004")
                .author("Test User")
                .title("Another Draft")
                .status(DocumentStatus.DRAFT)
                .build();

        BatchApproveRequest request = BatchApproveRequest.builder()
                .documentIds(Arrays.asList(2L, 4L))
                .comment("Batch approval")
                .build();

        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));
        when(documentRepository.findByIdWithLock(4L)).thenReturn(Optional.of(draftDocument2));
        when(documentRepository.save(any(Document.class))).thenReturn(submittedDocument);
        doThrow(new RegistryException("Registry error"))
                .when(registryService).createRegistryEntry(any(), any());

        BatchOperationResult result = documentService.approveDocuments(request, "batch-approver");

        assertNotNull(result);
        assertEquals(2, result.getTotal());
        assertEquals(0, result.getSuccessCount());
        assertEquals(2, result.getFailedCount());

        assertEquals(OperationResult.REGISTRY_ERROR, result.getResults().get(2L).getResult());
        assertEquals(OperationResult.CONFLICT, result.getResults().get(4L).getResult());
    }

    @Test
    void testConcurrentApproval_MultipleThreads_OnlyOneSuccess() throws Exception {
        int threads = 3;
        int attempts = 5;

        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));

        AtomicInteger saveCallCount = new AtomicInteger(0);
        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> {
            int callCount = saveCallCount.incrementAndGet();
            if (callCount > 1) {
                throw new OptimisticLockingFailureException("Optimistic lock failure");
            }
            return submittedDocument;
        });

        BatchOperationResult result = documentService.testConcurrentApproval(
                2L, threads, attempts, "concurrent-user");

        assertNotNull(result);
        assertEquals(attempts, result.getTotal());
        assertEquals(1, result.getSuccessCount()); // Только один должен успешно утвердить
        assertEquals(attempts - 1, result.getFailedCount());
    }

    @Test
    void searchDocuments_WithFilters_ReturnsFilteredResults() {
        SearchDocumentRequest request = SearchDocumentRequest.builder()
                .status(DocumentStatus.DRAFT)
                .author("John Doe")
                .page(0)
                .size(10)
                .build();

        Page<Document> documentPage = new PageImpl<>(List.of(draftDocument));
        when(documentRepository.searchDocuments(
                eq(DocumentStatus.DRAFT),
                eq("John Doe"),
                any(),
                any(),
                eq(true),
                any(Pageable.class)
        )).thenReturn(documentPage);

        Page<DocumentResponse> result = documentService.searchDocuments(request);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().size());

        DocumentResponse firstResult = result.getContent().get(0);
        assertEquals(1L, firstResult.getId());
        assertEquals("John Doe", firstResult.getAuthor());
        assertEquals(DocumentStatus.DRAFT, firstResult.getStatus());
    }

    @Test
    void searchDocuments_WithoutFilters_ReturnsAllDocuments() {
        SearchDocumentRequest request = SearchDocumentRequest.builder()
                .page(0)
                .size(20)
                .build();

        List<Document> documents = Arrays.asList(draftDocument, submittedDocument, approvedDocument);
        Page<Document> documentPage = new PageImpl<>(documents);

        when(documentRepository.searchDocuments(
                isNull(),
                isNull(),
                any(),
                any(),
                eq(true),
                any(Pageable.class)
        )).thenReturn(documentPage);

        Page<DocumentResponse> result = documentService.searchDocuments(request);

        assertNotNull(result);
        assertEquals(3, result.getTotalElements());
        assertEquals(3, result.getContent().size());
    }

    @Test
    void searchDocuments_WithDateFilters_ReturnsCorrectResults() {
        LocalDateTime startDate = LocalDateTime.now().minusDays(7);
        LocalDateTime endDate = LocalDateTime.now();

        SearchDocumentRequest request = SearchDocumentRequest.builder()
                .startDate(startDate)
                .endDate(endDate)
                .filterByCreationDate(false)
                .page(0)
                .size(10)
                .build();

        Page<Document> documentPage = new PageImpl<>(List.of(submittedDocument));
        when(documentRepository.searchDocuments(
                isNull(),
                isNull(),
                eq(startDate),
                eq(endDate),
                eq(false),
                any(Pageable.class)
        )).thenReturn(documentPage);

        Page<DocumentResponse> result = documentService.searchDocuments(request);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());

        DocumentResponse firstResult = result.getContent().get(0);
        assertEquals(2L, firstResult.getId());
        assertEquals(DocumentStatus.SUBMITTED, firstResult.getStatus());
    }

    @Test
    void submitDocument_WithEmptyComment_SuccessfullySubmits() {
        when(documentRepository.findByIdWithLock(1L)).thenReturn(Optional.of(draftDocument));
        when(documentRepository.save(any(Document.class))).thenReturn(draftDocument);

        documentService.submitDocument(1L, "test-user", null);

        assertEquals(DocumentStatus.SUBMITTED, draftDocument.getStatus());
        verify(documentRepository).save(draftDocument);
        verify(historyService).createHistoryEntry(any(), any(), any(), any());
    }

    @Test
    void approveDocument_WithEmptyComment_SuccessfullyApproves() {
        when(documentRepository.findByIdWithLock(2L)).thenReturn(Optional.of(submittedDocument));
        when(documentRepository.save(any(Document.class))).thenReturn(submittedDocument);

        documentService.approveDocument(2L, "approver-user", null);

        assertEquals(DocumentStatus.APPROVED, submittedDocument.getStatus());
        verify(documentRepository).save(submittedDocument);
        verify(historyService).createHistoryEntry(any(), any(), any(), any());
        verify(registryService).createRegistryEntry(any(), any());
    }
}
