package com.example.documentservice.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;


@Builder
@NoArgsConstructor
@AllArgsConstructor
@Data
public class ConcurrentApproveRequest {

    @Min(value = 1, message = "{concurrent.threads.min}")
    @Max(value = 50, message = "{concurrent.threads.max}")
    private int threads;

    @Min(value = 1, message = "{concurrent.attempts.min}")
    @Max(value = 100, message = "{concurrent.attempts.max}")
    private int attempts;
}
