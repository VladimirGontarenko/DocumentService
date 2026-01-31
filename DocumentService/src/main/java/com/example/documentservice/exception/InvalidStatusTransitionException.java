package com.example.documentservice.exception;

import com.example.documentservice.enums.DocumentStatus;
import lombok.Getter;

@Getter
public class InvalidStatusTransitionException extends RuntimeException {

    private final DocumentStatus currentStatus;
    private final DocumentStatus targetStatus;

    public InvalidStatusTransitionException(DocumentStatus currentStatus, DocumentStatus targetStatus) {
        super(String.format("Invalid status transition from %s to %s", currentStatus, targetStatus));
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public InvalidStatusTransitionException(String message) {
        super(message);
        this.currentStatus = null;
        this.targetStatus = null;
    }
}
