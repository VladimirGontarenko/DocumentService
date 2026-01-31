package com.example.documentservice.service.impl;

import com.example.documentservice.entity.Document;
import com.example.documentservice.entity.DocumentHistory;
import com.example.documentservice.enums.DocumentAction;
import com.example.documentservice.repository.DocumentHistoryRepository;
import com.example.documentservice.service.DocumentHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@RequiredArgsConstructor
@Service
public class DocumentHistoryServiceImpl implements DocumentHistoryService {
    private final DocumentHistoryRepository historyRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createHistoryEntry(Document document, String actor, DocumentAction action, String comment) {
        DocumentHistory history = DocumentHistory.builder()
                .document(document)
                .actor(actor)
                .action(action)
                .actionDate(LocalDateTime.now())
                .comment(comment)
                .build();

        historyRepository.save(history);
    }
}
