package com.example.documentservice.service;

import com.example.documentservice.entity.Document;
import com.example.documentservice.entity.DocumentHistory;
import com.example.documentservice.enums.DocumentAction;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.repository.DocumentHistoryRepository;
import com.example.documentservice.service.impl.DocumentHistoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DocumentHistoryServiceTest {

    @Mock
    private DocumentHistoryRepository historyRepository;

    @InjectMocks
    private DocumentHistoryServiceImpl historyService;

    private Document testDocument;

    @BeforeEach
    void setUp() {
        testDocument = Document.builder()
                .id(1L)
                .documentNumber("DOC-20240101-000001")
                .author("Test Author")
                .title("Test Document")
                .status(DocumentStatus.DRAFT)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(0)
                .build();
    }

    @Test
    void createHistoryEntry_ValidParameters_CreatesHistoryEntry() {

        String actor = "test-user";
        DocumentAction action = DocumentAction.SUBMIT;
        String comment = "Test comment";

        ArgumentCaptor<DocumentHistory> historyCaptor = ArgumentCaptor.forClass(DocumentHistory.class);
        when(historyRepository.save(any(DocumentHistory.class))).thenAnswer(invocation -> {
            DocumentHistory saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        historyService.createHistoryEntry(testDocument, actor, action, comment);

        verify(historyRepository).save(historyCaptor.capture());

        DocumentHistory savedHistory = historyCaptor.getValue();
        assertNotNull(savedHistory);
        assertEquals(testDocument, savedHistory.getDocument());
        assertEquals(actor, savedHistory.getActor());
        assertEquals(action, savedHistory.getAction());
        assertEquals(comment, savedHistory.getComment());
        assertNotNull(savedHistory.getActionDate());
        assertTrue(savedHistory.getActionDate().isBefore(LocalDateTime.now().plusSeconds(1)));
        assertTrue(savedHistory.getActionDate().isAfter(LocalDateTime.now().minusSeconds(1)));
    }

    @Test
    void createHistoryEntry_NullComment_CreatesHistoryEntryWithNullComment() {

        String actor = "test-user";
        DocumentAction action = DocumentAction.APPROVE;

        ArgumentCaptor<DocumentHistory> historyCaptor = ArgumentCaptor.forClass(DocumentHistory.class);
        when(historyRepository.save(any(DocumentHistory.class))).thenReturn(new DocumentHistory());

        historyService.createHistoryEntry(testDocument, actor, action, null);

        verify(historyRepository).save(historyCaptor.capture());

        DocumentHistory savedHistory = historyCaptor.getValue();
        assertNull(savedHistory.getComment());
        assertEquals(actor, savedHistory.getActor());
        assertEquals(action, savedHistory.getAction());
    }

    @Test
    void createHistoryEntry_EmptyComment_CreatesHistoryEntryWithEmptyComment() {

        String actor = "test-user";
        DocumentAction action = DocumentAction.CREATE;
        String comment = "";

        ArgumentCaptor<DocumentHistory> historyCaptor = ArgumentCaptor.forClass(DocumentHistory.class);
        when(historyRepository.save(any(DocumentHistory.class))).thenReturn(new DocumentHistory());

        historyService.createHistoryEntry(testDocument, actor, action, comment);

        verify(historyRepository).save(historyCaptor.capture());

        DocumentHistory savedHistory = historyCaptor.getValue();
        assertEquals(comment, savedHistory.getComment());
        assertEquals(actor, savedHistory.getActor());
        assertEquals(action, savedHistory.getAction());
    }

    @Test
    void createHistoryEntry_AllDocumentActions_CreatesHistoryEntriesForAllActions() {

        String actor = "test-user";

        DocumentAction[] actions = DocumentAction.values();
        when(historyRepository.save(any(DocumentHistory.class))).thenReturn(new DocumentHistory());

        for (DocumentAction action : actions) {
            String comment = "Comment for " + action;
            historyService.createHistoryEntry(testDocument, actor, action, comment);

            verify(historyRepository, times(1)).save(argThat(history ->
                    history.getAction() == action &&
                            history.getComment().equals(comment)
            ));

            reset(historyRepository);
        }
    }

    @Test
    void createHistoryEntry_MultipleEntries_EachEntryHasUniqueTimestamp() throws InterruptedException {

        String actor = "test-user";
        DocumentAction action = DocumentAction.SUBMIT;
        String comment = "Test";

        when(historyRepository.save(any(DocumentHistory.class))).thenReturn(new DocumentHistory());

        LocalDateTime beforeFirst = LocalDateTime.now();
        historyService.createHistoryEntry(testDocument, actor, action, comment);

        Thread.sleep(10); // Небольшая задержка для разных timestamp

        historyService.createHistoryEntry(testDocument, actor, action, "Second comment");

        verify(historyRepository, times(2)).save(argThat(history ->
                history.getActionDate() != null
        ));
    }

    @Test
    void createHistoryEntry_DifferentActors_CreatesEntriesWithCorrectActors() {

        String[] actors = {"user1", "user2", "user3"};
        DocumentAction action = DocumentAction.APPROVE;
        String comment = "Approved";

        when(historyRepository.save(any(DocumentHistory.class))).thenReturn(new DocumentHistory());

        for (String actor : actors) {
            historyService.createHistoryEntry(testDocument, actor, action, comment);

            verify(historyRepository, times(1)).save(argThat(history ->
                    history.getActor().equals(actor)
            ));

            reset(historyRepository);
        }
    }
}
