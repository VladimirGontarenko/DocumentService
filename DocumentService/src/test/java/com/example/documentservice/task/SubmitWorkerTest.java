package com.example.documentservice.task;

import com.example.documentservice.dto.request.BatchOperationRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.enums.OperationResult;
import com.example.documentservice.repository.DocumentRepository;
import com.example.documentservice.service.DocumentService;
import org.junit.Test;
import org.junit.jupiter.api.BeforeEach;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class SubmitWorkerTest {

    @Mock
    private DocumentService documentService;

    @Mock
    private DocumentRepository documentRepository;

    @InjectMocks
    private SubmitWorker submitWorker;

    private Document draftDocument1;
    private Document draftDocument2;

    @BeforeEach
    void setUp() {
        draftDocument1 = Document.builder()
                .id(1L)
                .documentNumber("DOC-20240101-000001")
                .author("Author 1")
                .title("Draft Document 1")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now().minusHours(2))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .version(0)
                .build();

        draftDocument2 = Document.builder()
                .id(2L)
                .documentNumber("DOC-20240101-000002")
                .author("Author 2")
                .title("Draft Document 2")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now().minusHours(1))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .version(0)
                .build();
    }

    @Test
    void processDraftDocuments_WhenDocumentsFound_ProcessesBatch() {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "createdAt"));
        List<Document> draftDocuments = Arrays.asList(draftDocument1, draftDocument2);

        when(documentRepository.findDraftDocuments(pageable)).thenReturn(draftDocuments);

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
                .processingTimeMs(150)
                .results(results)
                .build();

        when(documentService.submitDocuments(any(BatchOperationRequest.class), eq("SYSTEM_SUBMIT_WORKER")))
                .thenReturn(batchResult);

        submitWorker.processDraftDocuments();

        verify(documentRepository).findDraftDocuments(pageable);
        verify(documentService).submitDocuments(
                argThat(request ->
                        request.getDocumentIds().size() == 2 &&
                                request.getDocumentIds().contains(1L) &&
                                request.getDocumentIds().contains(2L)),
                eq("SYSTEM_SUBMIT_WORKER")
        );
    }

    @Test
    void processDraftDocuments_WhenNoDocuments_DoesNothing() {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "createdAt"));
        when(documentRepository.findDraftDocuments(pageable)).thenReturn(List.of());

        submitWorker.processDraftDocuments();
        verify(documentRepository).findDraftDocuments(pageable);
        verify(documentService, never()).submitDocuments(any(), any());
    }

    @Test
    void processDraftDocuments_WithPartialFailures_LogsErrors() {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "createdAt"));
        List<Document> draftDocuments = Arrays.asList(draftDocument1, draftDocument2);

        when(documentRepository.findDraftDocuments(pageable)).thenReturn(draftDocuments);

        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();
        results.put(1L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.SUCCESS)
                .build());
        results.put(2L, BatchOperationResult.OperationDetail.builder()
                .result(OperationResult.CONFLICT)
                .errorMessage("Document already submitted")
                .build());

        BatchOperationResult batchResult = BatchOperationResult.builder()
                .total(2)
                .successCount(1)
                .failedCount(1)
                .processingTimeMs(100)
                .results(results)
                .build();

        when(documentService.submitDocuments(any(BatchOperationRequest.class), eq("SYSTEM_SUBMIT_WORKER")))
                .thenReturn(batchResult);

        submitWorker.processDraftDocuments();

        verify(documentService).submitDocuments(any(), any());
    }

    @Test
    void processDraftDocuments_WhenExceptionOccurs_ContinuesGracefully() {

        Pageable pageable = PageRequest.of(0, 100, Sort.by(Sort.Direction.ASC, "createdAt"));
        when(documentRepository.findDraftDocuments(pageable))
                .thenThrow(new RuntimeException("Database error"));

        assertDoesNotThrow(() -> submitWorker.processDraftDocuments());

        verify(documentRepository).findDraftDocuments(pageable);
        verify(documentService, never()).submitDocuments(any(), any());
    }

    @Test
    void processBatchManually_WithCustomSize_ProcessesCorrectBatchSize() {

        int customBatchSize = 50;
        Pageable pageable = PageRequest.of(0, customBatchSize, Sort.by(Sort.Direction.ASC, "createdAt"));
        List<Document> draftDocuments = List.of(draftDocument1);

        when(documentRepository.findDraftDocuments(pageable)).thenReturn(draftDocuments);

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

        when(documentService.submitDocuments(any(BatchOperationRequest.class), eq("MANUAL_SUBMIT_WORKER")))
                .thenReturn(batchResult);


        BatchOperationResult result = submitWorker.processBatchManually(customBatchSize);

        assertNotNull(result);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getSuccessCount());
        assertEquals(0, result.getFailedCount());

        verify(documentRepository).findDraftDocuments(pageable);
        verify(documentService).submitDocuments(
                argThat(request -> request.getDocumentIds().size() == 1),
                eq("MANUAL_SUBMIT_WORKER")
        );
    }

    @Test
    void processBatchManually_NoDocuments_ReturnsEmptyResult() {

        int customBatchSize = 50;
        Pageable pageable = PageRequest.of(0, customBatchSize, Sort.by(Sort.Direction.ASC, "createdAt"));

        when(documentRepository.findDraftDocuments(pageable)).thenReturn(List.of());

        BatchOperationResult result = submitWorker.processBatchManually(customBatchSize);

        assertNotNull(result);
        assertEquals(0, result.getTotal());
        assertEquals(0, result.getSuccessCount());
        assertEquals(0, result.getFailedCount());

        verify(documentRepository).findDraftDocuments(pageable);
        verify(documentService, never()).submitDocuments(any(), any());
    }

    @Test
    void processBatchManually_WhenServiceThrowsException_PropagatesException() {

        int customBatchSize = 50;
        Pageable pageable = PageRequest.of(0, customBatchSize, Sort.by(Sort.Direction.ASC, "createdAt"));
        List<Document> draftDocuments = List.of(draftDocument1);

        when(documentRepository.findDraftDocuments(pageable)).thenReturn(draftDocuments);
        when(documentService.submitDocuments(any(BatchOperationRequest.class), eq("MANUAL_SUBMIT_WORKER")))
                .thenThrow(new RuntimeException("Service error"));

        assertThrows(RuntimeException.class,
                () -> submitWorker.processBatchManually(customBatchSize));

        verify(documentRepository).findDraftDocuments(pageable);
        verify(documentService).submitDocuments(any(), any());
    }
}
