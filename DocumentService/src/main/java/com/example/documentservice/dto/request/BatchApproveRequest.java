package com.example.documentservice.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Size;
import java.util.List;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Data
public class BatchApproveRequest {
    @NotEmpty(message = "{batch.ids.required}")
    @Size(max = 1000, message = "{batch.ids.size}")
    private List<Long> documentIds;
    @Size(max = 1000, message = "{comment.size}")
    private String comment;
}
