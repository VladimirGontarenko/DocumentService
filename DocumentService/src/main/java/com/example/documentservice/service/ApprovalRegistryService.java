package com.example.documentservice.service;

import com.example.documentservice.entity.Document;

public interface ApprovalRegistryService {
    void createRegistryEntry(Document document, String approvedBy);
}
