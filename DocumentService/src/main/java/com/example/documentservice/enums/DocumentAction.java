package com.example.documentservice.enums;


import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

@Getter
@RequiredArgsConstructor
public enum DocumentAction {
    CREATE("CREATE"),
    SUBMIT("SUBMIT"),
    APPROVE("APPROVE");

    private final String value;

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static DocumentAction fromValue(String value) {
        return Arrays.stream(DocumentAction.values())
                .filter(action -> action.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown action: " + value));
    }
}
