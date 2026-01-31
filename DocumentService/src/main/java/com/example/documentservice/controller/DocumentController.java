package com.example.documentservice.controller;

import com.example.documentservice.dto.request.BatchApproveRequest;
import com.example.documentservice.dto.request.BatchOperationRequest;
import com.example.documentservice.dto.request.ConcurrentApproveRequest;
import com.example.documentservice.dto.request.CreateDocumentRequest;
import com.example.documentservice.dto.request.SearchDocumentRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.dto.response.DocumentResponse;
import com.example.documentservice.exception.BatchSizeException;
import com.example.documentservice.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

@Validated
@RequestMapping("/documents")
@RequiredArgsConstructor
@RestController
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping
    public ResponseEntity<DocumentResponse> createDocument(
            @Valid @RequestBody CreateDocumentRequest request,
            @RequestHeader("X-Initiator") String initiator) {

        DocumentResponse response = documentService.createDocument(request, initiator);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DocumentResponse> getDocument(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean includeHistory) {

        DocumentResponse response = documentService.getDocument(id, includeHistory);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<Void> submitDocument(
            @PathVariable Long id,
            @RequestHeader("X-Initiator") String initiator,
            @RequestBody(required = false) String comment) {

        documentService.submitDocument(id, initiator, comment);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<Void> approveDocument(
            @PathVariable Long id,
            @RequestHeader("X-Initiator") String initiator,
            @RequestBody(required = false) String comment) {

        documentService.approveDocument(id, initiator, comment);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/batch/submit")
    public ResponseEntity<BatchOperationResult> batchSubmit(
            @Valid @RequestBody BatchOperationRequest request,
            @RequestHeader("X-Initiator") String initiator) {

        if (request.getDocumentIds().size() > 1000) {
            throw new BatchSizeException(1000);
        }

        BatchOperationResult result = documentService.submitDocuments(request, initiator);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/batch/approve")
    public ResponseEntity<BatchOperationResult> batchApprove(
            @Valid @RequestBody BatchApproveRequest request,
            @RequestHeader("X-Initiator") String initiator) {

        if (request.getDocumentIds().size() > 1000) {
            throw new BatchSizeException(1000);
        }

        BatchOperationResult result = documentService.approveDocuments(request, initiator);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{id}/concurrent-approve")
    public ResponseEntity<BatchOperationResult> testConcurrentApprove(
            @PathVariable Long id,
            @Valid @RequestBody ConcurrentApproveRequest request,
            @RequestHeader("X-Initiator") String initiator) {

        BatchOperationResult result = documentService.testConcurrentApproval(
                id, request.getThreads(), request.getAttempts(), initiator);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/search")
    public ResponseEntity<Page<DocumentResponse>> searchDocuments(
            @Valid SearchDocumentRequest request) {

        Page<DocumentResponse> result = documentService.searchDocuments(request);
        return ResponseEntity.ok(result);
    }
}
