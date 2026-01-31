package com.example.documentservice.exception;

import lombok.Getter;

@Getter
public class DocumentNotFoundException extends RuntimeException {

    private final Long documentId;

    public DocumentNotFoundException(Long documentId) {
        super(String.format("Document with ID %d not found", documentId));
        this.documentId = documentId;
    }

    public DocumentNotFoundException(String message) {
        super(message);
        this.documentId = null;
    }
}
