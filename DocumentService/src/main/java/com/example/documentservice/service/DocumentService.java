package com.example.documentservice.service;

import com.example.documentservice.dto.request.BatchApproveRequest;
import com.example.documentservice.dto.request.BatchOperationRequest;
import com.example.documentservice.dto.request.CreateDocumentRequest;
import com.example.documentservice.dto.request.SearchDocumentRequest;
import com.example.documentservice.dto.response.BatchOperationResult;
import com.example.documentservice.dto.response.DocumentResponse;
import org.springframework.data.domain.Page;

public interface DocumentService {
    DocumentResponse createDocument(CreateDocumentRequest request, String initiator);

    DocumentResponse getDocument(Long id, boolean includeHistory);

    void submitDocument(Long documentId, String initiator, String comment);

    void approveDocument(Long documentId, String initiator, String comment);

    BatchOperationResult submitDocuments(BatchOperationRequest request, String initiator);

    BatchOperationResult approveDocuments(BatchApproveRequest request, String initiator);

    BatchOperationResult testConcurrentApproval(Long documentId, int threads, int attempts, String initiator);

    Page<DocumentResponse> searchDocuments(SearchDocumentRequest request);
}
