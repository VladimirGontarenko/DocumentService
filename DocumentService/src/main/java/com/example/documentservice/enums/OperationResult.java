package com.example.documentservice.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

@Getter
@RequiredArgsConstructor
public enum OperationResult {
    SUCCESS("SUCCESS"),
    NOT_FOUND("NOT_FOUND"),
    CONFLICT("CONFLICT"),
    REGISTRY_ERROR("REGISTRY_ERROR"),
    ERROR("ERROR");

    private final String value;

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static OperationResult fromValue(String value) {
        return Arrays.stream(OperationResult.values())
                .filter(result -> result.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown result: " + value));
    }
}
