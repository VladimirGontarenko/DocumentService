package com.example.documentservice.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;


@Builder
@NoArgsConstructor
@AllArgsConstructor
@Data
public class CreateDocumentRequest {
    @NotBlank(message = "{document.author.required}")
    @Size(max = 100, message = "{document.author.size}")
    private String author;

    @NotBlank(message = "{document.title.required}")
    @Size(max = 255, message = "{document.title.size}")
    private String title;
}
