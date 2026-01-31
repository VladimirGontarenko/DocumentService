package com.example.documentservice.task;

import com.example.documentservice.dto.request.BatchApproveRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.enums.OperationResult;
import com.example.documentservice.repository.DocumentRepository;
import com.example.documentservice.service.DocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@Component
public class ApproveWorker {
    private final DocumentService documentService;
    private final DocumentRepository documentRepository;

    @Value("${app.batch.size:100}")
    private int batchSize;

    @Value("${app.workers.approve.enabled:true}")
    private boolean enabled;

    @Value("${app.workers.approve.initial-delay:15000}")
    private long initialDelay;

    @Value("${app.workers.approve.max-retries:3}")
    private int maxRetries;

    @Scheduled(fixedDelayString = "${app.workers.approve.interval:10000}", initialDelay = 15000)
    @Transactional(propagation = Propagation.REQUIRED)
    public void processSubmittedDocuments() {
        if (!enabled) {
            log.debug("Approve worker is disabled");
            return;
        }

        long startTime = System.currentTimeMillis();
        log.info("Approve worker started, batch size: {}", batchSize);

        try {
            Pageable pageable = PageRequest.of(0, batchSize, Sort.by(Sort.Direction.ASC, "updatedAt"));
            List<Document> submittedDocuments = documentRepository.findSubmittedDocuments(pageable);

            if (submittedDocuments.isEmpty()) {
                log.debug("No SUBMITTED documents found to process");
                return;
            }

            log.info("Found {} SUBMITTED documents to process", submittedDocuments.size());

            List<Long> documentIds = submittedDocuments.stream()
                    .map(Document::getId)
                    .collect(Collectors.toList());

            BatchApproveRequest request = BatchApproveRequest.builder()
                    .documentIds(documentIds)
                    .comment("Approved by system worker")
                    .build();

            BatchOperationResult result = approveWithRetry(request, maxRetries);

            long processingTime = System.currentTimeMillis() - startTime;

            log.info("Approve worker batch processed in {}ms: total={}, success={}, failed={}",
                    processingTime, result.getTotal(), result.getSuccessCount(), result.getFailedCount());

            analyzeAndLogResults(result);

            long remainingSubmitted = documentRepository.countByStatus(DocumentStatus.SUBMITTED);
            log.info("Remaining SUBMITTED documents to process: {}", remainingSubmitted);

        } catch (Exception e) {
            log.error("Error in approve worker", e);
        } finally {
            long totalTime = System.currentTimeMillis() - startTime;
            log.debug("Approve worker finished in {}ms", totalTime);
        }
    }

    private BatchOperationResult approveWithRetry(BatchApproveRequest request, int maxRetries) {
        BatchOperationResult finalResult = null;

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            log.debug("Approve attempt {}/{}", attempt, maxRetries);

            try {
                finalResult = documentService.approveDocuments(request, "SYSTEM_APPROVE_WORKER");

                if (finalResult.getFailedCount() == 0 ||
                        !hasRegistryErrors(finalResult)) {
                    break;
                }

                if (attempt < maxRetries) {
                    log.warn("Registry errors detected, retrying (attempt {}/{})",
                            attempt, maxRetries);

                    try {
                        Thread.sleep(1000 * attempt);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }

            } catch (Exception e) {
                log.error("Error during approve attempt {}: {}", attempt, e.getMessage());
                if (attempt == maxRetries) {
                    throw e;
                }
            }
        }

        return finalResult;
    }

    private boolean hasRegistryErrors(BatchOperationResult result) {
        return result.getResults().values().stream()
                .anyMatch(detail -> detail.getResult() == OperationResult.REGISTRY_ERROR);
    }

    private void analyzeAndLogResults(BatchOperationResult result) {
        if (result == null) {
            return;
        }

        long successCount = result.getResults().values().stream()
                .filter(detail -> detail.getResult() == OperationResult.SUCCESS)
                .count();

        long notFoundCount = result.getResults().values().stream()
                .filter(detail -> detail.getResult() == OperationResult.NOT_FOUND)
                .count();

        long conflictCount = result.getResults().values().stream()
                .filter(detail -> detail.getResult() == OperationResult.CONFLICT)
                .count();

        long registryErrorCount = result.getResults().values().stream()
                .filter(detail -> detail.getResult() == OperationResult.REGISTRY_ERROR)
                .count();

        long otherErrorCount = result.getResults().values().stream()
                .filter(detail -> detail.getResult() == OperationResult.ERROR)
                .count();

        log.info("Approve results breakdown: success={}, not_found={}, conflict={}, registry_error={}, other_error={}",
                successCount, notFoundCount, conflictCount, registryErrorCount, otherErrorCount);

        if (result.getFailedCount() > 0) {
            result.getResults().forEach((docId, detail) -> {
                if (detail.getResult() != OperationResult.SUCCESS) {
                    log.warn("Document {} approval failed: {} - {}",
                            docId, detail.getResult(), detail.getErrorMessage());
                }
            });
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public BatchOperationResult processBatchManually(int customBatchSize) {
        log.info("Manual approve worker started with batch size: {}", customBatchSize);

        long startTime = System.currentTimeMillis();

        try {
            Pageable pageable = PageRequest.of(0, customBatchSize, Sort.by(Sort.Direction.ASC, "updatedAt"));
            List<Document> submittedDocuments = documentRepository.findSubmittedDocuments(pageable);

            if (submittedDocuments.isEmpty()) {
                log.info("No SUBMITTED documents found for manual processing");
                return BatchOperationResult.builder()
                        .total(0)
                        .successCount(0)
                        .failedCount(0)
                        .processingTimeMs(System.currentTimeMillis() - startTime)
                        .build();
            }

            List<Long> documentIds = submittedDocuments.stream()
                    .map(Document::getId)
                    .collect(Collectors.toList());

            BatchApproveRequest request = BatchApproveRequest.builder()
                    .documentIds(documentIds)
                    .comment("Approved by manual worker")
                    .build();

            BatchOperationResult result = approveWithRetry(request, maxRetries);

            log.info("Manual approve worker completed: total={}, success={}, failed={}",
                    result.getTotal(), result.getSuccessCount(), result.getFailedCount());

            return result;

        } catch (Exception e) {
            log.error("Error in manual approve worker", e);
            throw e;
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public BatchOperationResult processSpecificDocuments(List<Long> documentIds, String comment) {
        log.info("Processing specific documents: {}", documentIds.size());

        if (documentIds.isEmpty()) {
            return BatchOperationResult.builder()
                    .total(0)
                    .successCount(0)
                    .failedCount(0)
                    .processingTimeMs(0)
                    .build();
        }

        try {
            BatchApproveRequest request = BatchApproveRequest.builder()
                    .documentIds(documentIds)
                    .comment(comment != null ? comment : "Approved by specific worker")
                    .build();

            return approveWithRetry(request, maxRetries);

        } catch (Exception e) {
            log.error("Error processing specific documents", e);
            throw e;
        }
    }
}
