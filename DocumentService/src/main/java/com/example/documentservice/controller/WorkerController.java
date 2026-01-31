package com.example.documentservice.controller;

import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.task.ApproveWorker;
import com.example.documentservice.task.SubmitWorker;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@RequestMapping("/workers")
@RestController
public class WorkerController {

    private final SubmitWorker submitWorker;
    private final ApproveWorker approveWorker;

    @Value("${app.batch.size:100}")
    private int defaultBatchSize;

    @PostMapping("/submit/manual")
    public ResponseEntity<BatchOperationResult> manualSubmit(
            @RequestParam(required = false) Integer batchSize) {

        int size = batchSize != null ? batchSize : defaultBatchSize;
        BatchOperationResult result = submitWorker.processBatchManually(size);

        return ResponseEntity.ok(result);
    }

    @PostMapping("/approve/manual")
    public ResponseEntity<BatchOperationResult> manualApprove(
            @RequestParam(required = false) Integer batchSize) {

        int size = batchSize != null ? batchSize : defaultBatchSize;
        BatchOperationResult result = approveWorker.processBatchManually(size);

        return ResponseEntity.ok(result);
    }

    @PostMapping("/approve/specific")
    public ResponseEntity<BatchOperationResult> approveSpecificDocuments(
            @RequestBody List<Long> documentIds,
            @RequestParam(required = false) String comment) {

        if (documentIds.size() > 1000) {
            return ResponseEntity.badRequest()
                    .body(BatchOperationResult.builder()
                            .total(documentIds.size())
                            .successCount(0)
                            .failedCount(documentIds.size())
                            .processingTimeMs(0)
                            .build());
        }

        BatchOperationResult result = approveWorker.processSpecificDocuments(documentIds, comment);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getWorkerStatus() {
        Map<String, Object> status = Map.of(
                "submitWorker", Map.of(
                        "enabled", true,
                        "batchSize", defaultBatchSize,
                        "interval", "5000ms"
                ),
                "approveWorker", Map.of(
                        "enabled", true,
                        "batchSize", defaultBatchSize,
                        "interval", "10000ms",
                        "maxRetries", 3
                )
        );

        return ResponseEntity.ok(status);
    }
}
