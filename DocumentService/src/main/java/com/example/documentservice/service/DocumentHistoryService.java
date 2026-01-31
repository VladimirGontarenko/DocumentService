package com.example.documentservice.service;

import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentAction;

public interface DocumentHistoryService {
    void createHistoryEntry(Document document, String actor, DocumentAction action, String comment);
}
