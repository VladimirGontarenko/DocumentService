package com.example.documentservice.controller;

import com.example.documentservice.BaseIntegrationTest;
import com.example.documentservice.dto.request.CreateDocumentRequest;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.repository.DocumentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Transactional
public class DocumentControllerIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DocumentRepository documentRepository;

    private Document testDocument;

    @BeforeEach
    void setUp() {

        documentRepository.deleteAll();

        testDocument = Document.builder()
                .documentNumber("DOC-INTEGRATION-001")
                .author("Integration Test Author")
                .title("Integration Test Document")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now().minusHours(1))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .version(0)
                .build();

        documentRepository.saveAndFlush(testDocument);
    }

    @Test
    void createDocument_ValidRequest_ReturnsCreatedDocument() throws Exception {

        CreateDocumentRequest request = CreateDocumentRequest.builder()
                .author("New Test Author")
                .title("New Test Document")
                .build();

        mockMvc.perform(post("/documents")
                        .header("X-Initiator", "integration-test-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.documentNumber", startsWith("DOC-")))
                .andExpect(jsonPath("$.author", is("New Test Author")))
                .andExpect(jsonPath("$.title", is("New Test Document")))
                .andExpect(jsonPath("$.status", is("DRAFT")));

        assertTrue(documentRepository.count() >= 2);
    }

    @Test
    void getDocument_ExistingDocument_ReturnsDocument() throws Exception {

        mockMvc.perform(get("/documents/{id}", testDocument.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(testDocument.getId().intValue())))
                .andExpect(jsonPath("$.documentNumber", is("DOC-INTEGRATION-001")))
                .andExpect(jsonPath("$.author", is("Integration Test Author")))
                .andExpect(jsonPath("$.title", is("Integration Test Document")))
                .andExpect(jsonPath("$.status", is("DRAFT")));
    }

    @Test
    void getDocument_NonExistingDocument_ReturnsNotFound() throws Exception {

        mockMvc.perform(get("/documents/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("not found")));
    }

    @Test
    void submitDocument_ValidDraftDocument_SuccessfullySubmits() throws Exception {

        mockMvc.perform(post("/documents/{id}/submit", testDocument.getId())
                        .header("X-Initiator", "submit-test-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("\"Integration test submission\""))
                .andExpect(status().isOk());

        Document updatedDocument = documentRepository.findById(testDocument.getId()).orElseThrow();
        assertEquals(DocumentStatus.SUBMITTED, updatedDocument.getStatus());
    }

    @Test
    void submitDocument_AlreadySubmittedDocument_ReturnsConflict() throws Exception {

        testDocument.setStatus(DocumentStatus.SUBMITTED);
        documentRepository.save(testDocument);

        mockMvc.perform(post("/documents/{id}/submit", testDocument.getId())
                        .header("X-Initiator", "submit-test-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("\"Already submitted\""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Invalid status transition")));
    }

    @Test
    void batchSubmit_MultipleDocuments_ReturnsPartialResults() throws Exception {

        Document draft2 = Document.builder()
                .documentNumber("DOC-INTEGRATION-002")
                .author("Author 2")
                .title("Document 2")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(0)
                .build();

        Document submitted = Document.builder()
                .documentNumber("DOC-INTEGRATION-003")
                .author("Author 3")
                .title("Document 3")
                .status(DocumentStatus.SUBMITTED)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(0)
                .build();

        documentRepository.save(draft2);
        documentRepository.save(submitted);

        String requestBody = """
                {
                    "documentIds": [%d, %d, %d, 999999]
                }
                """.formatted(
                testDocument.getId(),
                draft2.getId(),
                submitted.getId()
        );

        mockMvc.perform(post("/documents/batch/submit")
                        .header("X-Initiator", "batch-test-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(4)))
                .andExpect(jsonPath("$.successCount", is(2))) // Только два DRAFT документа
                .andExpect(jsonPath("$.failedCount", is(2))); // SUBMITTED и несуществующий
    }

    @Test
    void searchDocuments_WithFilters_ReturnsFilteredResults() throws Exception {

        Document draft2 = Document.builder()
                .documentNumber("DOC-SEARCH-001")
                .author("Search Author")
                .title("Search Draft Document")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now().minusHours(2))
                .updatedAt(LocalDateTime.now().minusHours(2))
                .version(0)
                .build();

        Document submitted2 = Document.builder()
                .documentNumber("DOC-SEARCH-002")
                .author("Search Author")
                .title("Search Submitted Document")
                .status(DocumentStatus.SUBMITTED)
                .createdAt(LocalDateTime.now().minusHours(1))
                .updatedAt(LocalDateTime.now().minusHours(1))
                .version(0)
                .build();

        documentRepository.save(draft2);
        documentRepository.save(submitted2);

        mockMvc.perform(get("/documents/search")
                        .param("author", "Search Author"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.content[0].author", is("Search Author")))
                .andExpect(jsonPath("$.content[1].author", is("Search Author")));

        mockMvc.perform(get("/documents/search")
                        .param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("DRAFT"))));

        mockMvc.perform(get("/documents/search")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(lessThanOrEqualTo(2))));
    }

    @Test
    void concurrentApprove_TestConcurrentApproval_ReturnsResults() throws Exception {

        testDocument.setStatus(DocumentStatus.SUBMITTED);
        documentRepository.save(testDocument);

        String requestBody = """
                {
                    "threads": 2,
                    "attempts": 3
                }
                """;

        mockMvc.perform(post("/documents/{id}/concurrent-approve", testDocument.getId())
                        .header("X-Initiator", "concurrent-test-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", is(3)))
                .andExpect(jsonPath("$.successCount", is(1)))
                .andExpect(jsonPath("$.failedCount", is(2)));

        Document finalDocument = documentRepository.findById(testDocument.getId()).orElseThrow();
        assertEquals(DocumentStatus.APPROVED, finalDocument.getStatus());
    }

    @Test
    void batchSubmit_TooManyDocuments_ReturnsBadRequest() throws Exception {

        StringBuilder ids = new StringBuilder("[1");
        for (int i = 2; i <= 1001; i++) {
            ids.append(",").append(i);
        }
        ids.append("]");

        String requestBody = """
                {
                    "documentIds": %s
                }
                """.formatted(ids.toString());

        mockMvc.perform(post("/documents/batch/submit")
                        .header("X-Initiator", "batch-test-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Maximum 1000")));
    }
}
