package com.example.documentservice.task;

import com.example.documentservice.dto.request.BatchOperationRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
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
public class SubmitWorker {

    private final DocumentService documentService;
    private final DocumentRepository documentRepository;

    @Value("${app.batch.size:100}")
    private int batchSize;

    @Value("${app.workers.submit.enabled:true}")
    private boolean enabled;

    @Value("${app.workers.submit.initial-delay:10000}")
    private long initialDelay;

    @Scheduled(fixedDelayString = "${app.workers.submit.interval:5000}", initialDelay = 10000)
    @Transactional(propagation = Propagation.REQUIRED)
    public void processDraftDocuments() {
        if (!enabled) {
            log.debug("Submit worker is disabled");
            return;
        }

        long startTime = System.currentTimeMillis();
        log.info("Submit worker started, batch size: {}", batchSize);

        try {
            Pageable pageable = PageRequest.of(0, batchSize, Sort.by(Sort.Direction.ASC, "createdAt"));
            List<Document> draftDocuments = documentRepository.findDraftDocuments(pageable);

            if (draftDocuments.isEmpty()) {
                log.debug("No DRAFT documents found to process");
                return;
            }

            log.info("Found {} DRAFT documents to process", draftDocuments.size());

            List<Long> documentIds = draftDocuments.stream()
                    .map(Document::getId)
                    .collect(Collectors.toList());

            BatchOperationRequest request = BatchOperationRequest.builder()
                    .documentIds(documentIds)
                    .build();

            BatchOperationResult result = documentService.submitDocuments(request, "SYSTEM_SUBMIT_WORKER");

            long processingTime = System.currentTimeMillis() - startTime;

            log.info("Submit worker batch processed in {}ms: total={}, success={}, failed={}",
                    processingTime, result.getTotal(), result.getSuccessCount(), result.getFailedCount());

            if (result.getFailedCount() > 0) {
                result.getResults().forEach((docId, detail) -> {
                    if (detail.getResult() != com.example.documentservice.enums.OperationResult.SUCCESS) {
                        log.warn("Document {} processing failed: {} - {}",
                                docId, detail.getResult(), detail.getErrorMessage());
                    }
                });
            }

            long remainingDrafts = documentRepository.countByStatus(DocumentStatus.DRAFT);
            log.info("Remaining DRAFT documents to process: {}", remainingDrafts);

        } catch (Exception e) {
            log.error("Error in submit worker", e);
        } finally {
            long totalTime = System.currentTimeMillis() - startTime;
            log.debug("Submit worker finished in {}ms", totalTime);
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public BatchOperationResult processBatchManually(int customBatchSize) {
        log.info("Manual submit worker started with batch size: {}", customBatchSize);

        long startTime = System.currentTimeMillis();

        try {
            Pageable pageable = PageRequest.of(0, customBatchSize, Sort.by(Sort.Direction.ASC, "createdAt"));
            List<Document> draftDocuments = documentRepository.findDraftDocuments(pageable);

            if (draftDocuments.isEmpty()) {
                log.info("No DRAFT documents found for manual processing");
                return BatchOperationResult.builder()
                        .total(0)
                        .successCount(0)
                        .failedCount(0)
                        .processingTimeMs(System.currentTimeMillis() - startTime)
                        .build();
            }

            List<Long> documentIds = draftDocuments.stream()
                    .map(Document::getId)
                    .collect(Collectors.toList());

            BatchOperationRequest request = BatchOperationRequest.builder()
                    .documentIds(documentIds)
                    .build();

            BatchOperationResult result = documentService.submitDocuments(request, "MANUAL_SUBMIT_WORKER");

            log.info("Manual submit worker completed: total={}, success={}, failed={}",
                    result.getTotal(), result.getSuccessCount(), result.getFailedCount());

            return result;

        } catch (Exception e) {
            log.error("Error in manual submit worker", e);
            throw e;
        }
    }
}
