package com.example.documentservice.service.impl;

import com.example.documentservice.dto.request.BatchApproveRequest;
import com.example.documentservice.dto.request.BatchOperationRequest;
import com.example.documentservice.dto.request.CreateDocumentRequest;
import com.example.documentservice.dto.request.SearchDocumentRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.dto.response.DocumentResponse;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentAction;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.enums.OperationResult;
import com.example.documentservice.exception.DocumentNotFoundException;
import com.example.documentservice.exception.InvalidStatusTransitionException;
import com.example.documentservice.exception.RegistryException;
import com.example.documentservice.mapper.DocumentMapper;
import com.example.documentservice.repository.DocumentRepository;
import com.example.documentservice.service.ApprovalRegistryService;
import com.example.documentservice.service.DocumentHistoryService;
import com.example.documentservice.service.DocumentService;
import com.example.documentservice.util.DocumentNumberGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@Slf4j
@RequiredArgsConstructor
@Service
public class DocumentServiceImpl implements DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentHistoryService historyService;
    private final ApprovalRegistryService registryService;
    private final DocumentNumberGenerator numberGenerator;

    @Override
    @Transactional
    public DocumentResponse createDocument(CreateDocumentRequest request, String initiator) {
        Document document = Document.builder()
                .documentNumber(numberGenerator.generate())
                .author(request.getAuthor())
                .title(request.getTitle())
                .status(DocumentStatus.DRAFT)
                .build();

        Document saved = documentRepository.save(document);

        historyService.createHistoryEntry(
                saved,
                initiator,
                DocumentAction.CREATE,
                "Document created"
        );

        log.info("Document created: id={}, number={}, initiator={}",
                saved.getId(), saved.getDocumentNumber(), initiator);

        return DocumentMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentResponse getDocument(Long id, boolean includeHistory) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException(id));

        if (includeHistory) {
            return DocumentMapper.toResponseWithHistory(document);
        }

        return DocumentMapper.toResponse(document);
    }

    @Override
    @Transactional
    public void submitDocument(Long documentId, String initiator, String comment) {
        Document document = documentRepository.findByIdWithLock(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        if (document.getStatus() != DocumentStatus.DRAFT) {
            throw new InvalidStatusTransitionException(
                    document.getStatus(), DocumentStatus.SUBMITTED);
        }

        document.setStatus(DocumentStatus.SUBMITTED);
        documentRepository.save(document);

        historyService.createHistoryEntry(
                document,
                initiator,
                DocumentAction.SUBMIT,
                comment
        );

        log.info("Document submitted: id={}, initiator={}", documentId, initiator);
    }

    @Override
    @Transactional(rollbackFor = RegistryException.class)
    public void approveDocument(Long documentId, String initiator, String comment) {
        Document document = documentRepository.findByIdWithLock(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));

        if (document.getStatus() != DocumentStatus.SUBMITTED) {
            throw new InvalidStatusTransitionException(
                    document.getStatus(), DocumentStatus.APPROVED);
        }

        document.setStatus(DocumentStatus.APPROVED);
        documentRepository.save(document);

        historyService.createHistoryEntry(
                document,
                initiator,
                DocumentAction.APPROVE,
                comment
        );

        try {
            registryService.createRegistryEntry(document, initiator);
            log.info("Document approved: id={}, initiator={}", documentId, initiator);
        } catch (Exception e) {
            log.error("Failed to create registry entry for document: {}", documentId, e);
            throw new RegistryException("Failed to create registry entry", e);
        }
    }

    @Override
    @Transactional
    public BatchOperationResult submitDocuments(BatchOperationRequest request, String initiator) {
        long startTime = System.currentTimeMillis();
        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();

        for (Long documentId : request.getDocumentIds()) {
            try {
                submitDocument(documentId, initiator, "Batch submit");
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.SUCCESS)
                        .build());
            } catch (DocumentNotFoundException e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.NOT_FOUND)
                        .errorMessage(e.getMessage())
                        .build());
            } catch (InvalidStatusTransitionException e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.CONFLICT)
                        .errorMessage(e.getMessage())
                        .build());
            } catch (Exception e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.ERROR)
                        .errorMessage(e.getMessage())
                        .build());
            }
        }

        long processingTime = System.currentTimeMillis() - startTime;
        int successCount = (int) results.values().stream()
                .filter(detail -> detail.getResult() == OperationResult.SUCCESS)
                .count();

        log.info("Batch submit completed: total={}, success={}, time={}ms",
                request.getDocumentIds().size(), successCount, processingTime);

        return BatchOperationResult.builder()
                .total(request.getDocumentIds().size())
                .successCount(successCount)
                .failedCount(request.getDocumentIds().size() - successCount)
                .processingTimeMs(processingTime)
                .results(results)
                .build();
    }

    @Override
    @Transactional
    public BatchOperationResult approveDocuments(BatchApproveRequest request, String initiator) {
        long startTime = System.currentTimeMillis();
        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();

        for (Long documentId : request.getDocumentIds()) {
            try {
                approveDocument(documentId, initiator, request.getComment());
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.SUCCESS)
                        .build());
            } catch (DocumentNotFoundException e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.NOT_FOUND)
                        .errorMessage(e.getMessage())
                        .build());
            } catch (InvalidStatusTransitionException e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.CONFLICT)
                        .errorMessage(e.getMessage())
                        .build());
            } catch (RegistryException e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.REGISTRY_ERROR)
                        .errorMessage(e.getMessage())
                        .build());
            } catch (Exception e) {
                results.put(documentId, BatchOperationResult.OperationDetail.builder()
                        .result(OperationResult.ERROR)
                        .errorMessage(e.getMessage())
                        .build());
            }
        }

        long processingTime = System.currentTimeMillis() - startTime;
        int successCount = (int) results.values().stream()
                .filter(detail -> detail.getResult() == OperationResult.SUCCESS)
                .count();

        log.info("Batch approve completed: total={}, success={}, time={}ms",
                request.getDocumentIds().size(), successCount, processingTime);

        return BatchOperationResult.builder()
                .total(request.getDocumentIds().size())
                .successCount(successCount)
                .failedCount(request.getDocumentIds().size() - successCount)
                .processingTimeMs(processingTime)
                .results(results)
                .build();
    }

    @Override
    public BatchOperationResult testConcurrentApproval(Long documentId, int threads, int attempts, String initiator) {
        Executor executor = Executors.newFixedThreadPool(threads);
        Map<Long, BatchOperationResult.OperationDetail> results = new HashMap<>();

        CompletableFuture<?>[] futures = new CompletableFuture[attempts];
        for (int i = 0; i < attempts; i++) {
            final int attempt = i;
            futures[i] = CompletableFuture.runAsync(() -> {
                try {
                    approveDocument(documentId, initiator + "-thread-" + attempt,
                            "Concurrent approval attempt " + attempt);
                    results.put((long) attempt, BatchOperationResult.OperationDetail.builder()
                            .result(OperationResult.SUCCESS)
                            .build());
                } catch (OptimisticLockingFailureException e) {
                    results.put((long) attempt, BatchOperationResult.OperationDetail.builder()
                            .result(OperationResult.CONFLICT)
                            .errorMessage("Optimistic lock failure")
                            .build());
                } catch (Exception e) {
                    results.put((long) attempt, BatchOperationResult.OperationDetail.builder()
                            .result(OperationResult.ERROR)
                            .errorMessage(e.getMessage())
                            .build());
                }
            }, executor);
        }

        CompletableFuture.allOf(futures).join();

        int successCount = (int) results.values().stream()
                .filter(detail -> detail.getResult() == OperationResult.SUCCESS)
                .count();

        Document finalDocument = documentRepository.findById(documentId).orElse(null);
        String finalStatus = finalDocument != null ? finalDocument.getStatus().name() : "UNKNOWN";

        log.info("Concurrent approval test completed: attempts={}, success={}, finalStatus={}",
                attempts, successCount, finalStatus);

        return BatchOperationResult.builder()
                .total(attempts)
                .successCount(successCount)
                .failedCount(attempts - successCount)
                .processingTimeMs(0)
                .results(results)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DocumentResponse> searchDocuments(SearchDocumentRequest request) {
        Sort sort = Sort.by(request.getSortDirection().equalsIgnoreCase("asc")
                        ? Sort.Direction.ASC
                        : Sort.Direction.DESC,
                request.getSortBy());

        Pageable pageable = PageRequest.of(request.getPage(), request.getSize(), sort);

        Page<Document> documents = documentRepository.searchDocuments(
                request.getStatus(),
                request.getAuthor(),
                request.getStartDate(),
                request.getEndDate(),
                request.isFilterByCreationDate(),
                pageable
        );

        return documents.map(DocumentMapper::toResponse);
    }
}
