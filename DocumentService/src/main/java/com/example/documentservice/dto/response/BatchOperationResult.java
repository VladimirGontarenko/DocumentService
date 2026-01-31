package com.example.documentservice.dto.response;

import com.example.documentservice.enums.OperationResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;


@Builder
@NoArgsConstructor
@AllArgsConstructor
@Data
public class BatchOperationResult {

    private int total;
    private int successCount;
    private int failedCount;
    private long processingTimeMs;
    private Map<Long, OperationDetail> results;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OperationDetail {
        private OperationResult result;
        private String errorMessage;
        private Map<String, Object> metadata;
    }
}
