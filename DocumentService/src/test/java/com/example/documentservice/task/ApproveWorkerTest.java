package com.example.documentservice.task;

import com.example.documentservice.dto.request.BatchApproveRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.enums.OperationResult;
import com.example.documentservice.repository.DocumentRepository;
import com.example.documentservice.service.DocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ApproveWorkerTest {
    @Mock
    private DocumentService documentService;

    @Mock
    private DocumentRepository documentRepository;

    @InjectMocks
    private ApproveWorker approveWorker;

    private Document submittedDocument1;
    private Document submittedDocument2;

    @BeforeEach
    void setUp() {
        submittedDocument1 = Document.builder()
                .id(1L)
                .documentNumber("DOC-20240101-000001")
                .author("Author 1")
                .title("Submitted Document 1")
                .status(DocumentStatus.SUBMITTED)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .version(0)
                .build();

        submittedDocument2 = Document.builder()
                .id(2L)
                .documentNumber("DOC-20240101-000002")
                .author("Author 2")
                .title("Submitted Document 2")
                .status(DocumentStatus.SUBMITTED)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .version(0)
                .build();
    }

    @Test
    void processSubmittedDocuments_WhenDocumentsFound_ProcessesBatch() {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "updatedAt"));
        List<Document> submittedDocuments = Arrays.asList(submittedDocument1, submittedDocument2);

        when(documentRepository.findSubmittedDocuments(pageable)).thenReturn(submittedDocuments);

        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();
        results.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());
        results.put(2L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());

        BatchOperationResult batchResult = BatchOperationResult.builder()
                .total(2)
                .successCount(2)
                .failedCount(0)
                .processingTimeMs(200)
                .results(results)
                .build();

        when(documentService.approveDocuments(any(BatchApproveRequest.class), eq("SYSTEM_APPROVE_WORKER")))
                .thenReturn(batchResult);

        approveWorker.processSubmittedDocuments();

        verify(documentRepository).findSubmittedDocuments(pageable);
        verify(documentService).approveDocuments(
                argThat(request ->
                        request.getDocumentIds().size() == 2 &&
                                request.getDocumentIds().contains(1L) &&
                                request.getDocumentIds().contains(2L) &&
                                "Approved by system worker".equals(request.getComment())),
                eq("SYSTEM_APPROVE_WORKER")
        );
    }

    @Test
    void processSubmittedDocuments_WithRegistryErrors_RetriesAppropriately() throws InterruptedException {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "updatedAt"));
        List<Document> submittedDocuments = List.of(submittedDocument1);

        when(documentRepository.findSubmittedDocuments(pageable)).thenReturn(submittedDocuments);

        Map<Long, BatchOperationResult.OperationDetail> errorResults = new HashMap<>();
        errorResults.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.REGISTRY_ERROR)
                .errorMessage("Registry database error")
                .build());

        BatchOperationResult errorResult = BatchOperationResult.builder()
                .total(1)
                .successCount(0)
                .failedCount(1)
                .processingTimeMs(100)
                .results(errorResults)
                .build();

        Map<Long, BatchOperationResult.OperationDetail> successResults = new HashMap<>();
        successResults.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());

        BatchOperationResult successResult = BatchOperationResult.builder()
                .total(1)
                .successCount(1)
                .failedCount(0)
                .processingTimeMs(50)
                .results(successResults)
                .build();

        when(documentService.approveDocuments(any(BatchApproveRequest.class), eq("SYSTEM_APPROVE_WORKER")))
                .thenReturn(errorResult)
                .thenReturn(successResult);

        approveWorker.processSubmittedDocuments();

        verify(documentService, times(2)).approveDocuments(any(), eq("SYSTEM_APPROVE_WORKER"));
    }

    @Test
    void processSubmittedDocuments_NoDocuments_DoesNothing() {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "updatedAt"));
        when(documentRepository.findSubmittedDocuments(pageable)).thenReturn(List.of());

        approveWorker.processSubmittedDocuments();

        verify(documentRepository).findSubmittedDocuments(pageable);
        verify(documentService, never()).approveDocuments(any(), any());
    }

    @Test
    void processBatchManually_ValidBatchSize_ProcessesCorrectly() {

        int customBatchSize = 75;
        Pageable pageable = PageRequest.of(0, customBatchSize, Sort.by(Sort.Direction.ASC, "updatedAt"));
        List<Document> submittedDocuments = List.of(submittedDocument1);

        when(documentRepository.findSubmittedDocuments(pageable)).thenReturn(submittedDocuments);

        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();
        results.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());

        BatchOperationResult batchResult = BatchOperationResult.builder()
                .total(1)
                .successCount(1)
                .failedCount(0)
                .processingTimeMs(80)
                .results(results)
                .build();

        when(documentService.approveDocuments(any(BatchApproveRequest.class), eq("SYSTEM_APPROVE_WORKER")))
                .thenReturn(batchResult);

        BatchOperationResult result = approveWorker.processBatchManually(customBatchSize);

        assertNotNull(result);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getSuccessCount());
        assertEquals(0, result.getFailedCount());

        verify(documentRepository).findSubmittedDocuments(pageable);
        verify(documentService).approveDocuments(any(), eq("SYSTEM_APPROVE_WORKER"));
    }

    @Test
    void processSpecificDocuments_ValidDocumentIds_ProcessesDocuments() {

        List<Long> documentIds = Arrays.asList(1L, 2L, 3L);
        String comment = "Specific approval for testing";

        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();
        results.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());
        results.put(2L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());
        results.put(3L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.CONFLICT)
                .errorMessage("Document not in SUBMITTED status")
                .build());

        BatchOperationResult batchResult = BatchOperationResult.builder()
                .total(3)
                .successCount(2)
                .failedCount(1)
                .processingTimeMs(120)
                .results(results)
                .build();

        when(documentService.approveDocuments(any(BatchApproveRequest.class), eq("SYSTEM_APPROVE_WORKER")))
                .thenReturn(batchResult);

        BatchOperationResult result = approveWorker.processSpecificDocuments(documentIds, comment);

        assertNotNull(result);
        assertEquals(3, result.getTotal());
        assertEquals(2, result.getSuccessCount());
        assertEquals(1, result.getFailedCount());

        verify(documentService).approveDocuments(
                argThat(request ->
                        request.getDocumentIds().size() == 3 &&
                                request.getComment().equals(comment)),
                eq("SYSTEM_APPROVE_WORKER")
        );
    }

    @Test
    void processSpecificDocuments_EmptyList_ReturnsEmptyResult() {

        List<Long> documentIds = List.of();
        String comment = "Test comment";

        BatchOperationResult result = approveWorker.processSpecificDocuments(documentIds, comment);

        assertNotNull(result);
        assertEquals(0, result.getTotal());
        assertEquals(0, result.getSuccessCount());
        assertEquals(0, result.getFailedCount());

        verify(documentService, never()).approveDocuments(any(), any());
    }

    @Test
    void processSpecificDocuments_NullComment_UsesDefaultComment() {

        List<Long> documentIds = List.of(1L);

        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();
        results.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());

        BatchOperationResult batchResult = BatchOperationResult.builder()
                .total(1)
                .successCount(1)
                .failedCount(0)
                .processingTimeMs(50)
                .results(results)
                .build();

        when(documentService.approveDocuments(any(BatchApproveRequest.class), eq("SYSTEM_APPROVE_WORKER")))
                .thenReturn(batchResult);

        BatchOperationResult result = approveWorker.processSpecificDocuments(documentIds, null);

        assertNotNull(result);
        verify(documentService).approveDocuments(
                argThat(request ->
                        "Approved by specific worker".equals(request.getComment())),
                eq("SYSTEM_APPROVE_WORKER")
        );
    }

    @Test
    void processSubmittedDocuments_WhenExceptionOccurs_HandlesGracefully() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "updatedAt"));
        when(documentRepository.findSubmittedDocuments(pageable))
                .thenThrow(new RuntimeException("Database connection error"));

        assertDoesNotThrow(() -> approveWorker.processSubmittedDocuments());

        verify(documentRepository).findSubmittedDocuments(pageable);
        verify(documentService, never()).approveDocuments(any(), any());
    }
}
