package com.example.documentservice.exception;

import lombok.Getter;

@Getter
public class BatchSizeException extends RuntimeException {
    public BatchSizeException(int maxSize) {
        super(String.format("Maximum %d documents allowed per batch", maxSize));
    }
}
