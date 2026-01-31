package com.example.documentservice.mapper;

import com.example.documentservice.dto.response.ApprovalRegistryResponse;
import com.example.documentservice.dto.response.DocumentHistoryResponse;
import com.example.documentservice.dto.response.DocumentResponse;
import com.example.documentservice.entity.ApprovalRegistry;
import com.example.documentservice.entity.Document;
import com.example.documentservice.entity.DocumentHistory;
import lombok.experimental.UtilityClass;

import java.util.List;
import java.util.stream.Collectors;

@UtilityClass
public class DocumentMapper {

    public static DocumentResponse toResponse(Document document) {
        return DocumentResponse.builder()
                .id(document.getId())
                .documentNumber(document.getDocumentNumber())
                .author(document.getAuthor())
                .title(document.getTitle())
                .status(document.getStatus())
                .createdAt(document.getCreatedAt())
                .updatedAt(document.getUpdatedAt())
                .version(document.getVersion())
                .build();
    }

    public static DocumentResponse toResponseWithHistory(Document document) {
        DocumentResponse response = toResponse(document);

        if (document.getHistory() != null && !document.getHistory().isEmpty()) {
            List<DocumentHistoryResponse> history = document.getHistory().stream()
                    .map(DocumentMapper::toResponse)
                    .collect(Collectors.toList());
            response.setHistory(history);
        }

        if (document.getApprovalRegistry() != null) {
            response.setApprovalRegistry(toResponse(document.getApprovalRegistry()));
        }

        return response;
    }

    public static DocumentHistoryResponse toResponse(DocumentHistory history) {
        return DocumentHistoryResponse.builder()
                .actor(history.getActor())
                .action(history.getAction())
                .actionDate(history.getActionDate())
                .comment(history.getComment())
                .build();
    }

    public static ApprovalRegistryResponse toResponse(ApprovalRegistry registry) {
        return ApprovalRegistryResponse.builder()
                .id(registry.getId())
                .approvedBy(registry.getApprovedBy())
                .approvedAt(registry.getApprovedAt())
                .registryNumber(registry.getRegistryNumber())
                .createdAt(registry.getCreatedAt())
                .build();
    }
}
