package com.example.documentservice.service.impl;

import com.example.documentservice.entity.ApprovalRegistry;
import com.example.documentservice.entity.Document;
import com.example.documentservice.repository.ApprovalRegistryRepository;
import com.example.documentservice.service.ApprovalRegistryService;
import com.example.documentservice.util.RegistryNumberGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@RequiredArgsConstructor
@Service
public class ApprovalRegistryServiceImpl implements ApprovalRegistryService {

    private final ApprovalRegistryRepository registryRepository;
    private final RegistryNumberGenerator numberGenerator;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createRegistryEntry(Document document, String approvedBy) {
        String registryNumber;
        int attempts = 0;

        do {
            registryNumber = numberGenerator.generate();
            attempts++;
            if (attempts > 10) {
                throw new RuntimeException("Failed to generate unique registry number");
            }
        } while (registryRepository.existsByRegistryNumber(registryNumber));

        ApprovalRegistry registry = ApprovalRegistry.builder()
                .document(document)
                .approvedBy(approvedBy)
                .approvedAt(LocalDateTime.now())
                .registryNumber(registryNumber)
                .build();

        registryRepository.save(registry);
    }
}
