package com.example.documentservice.service;

import com.example.documentservice.entity.ApprovalRegistry;
import com.example.documentservice.entity.Document;
import com.example.documentservice.enums.DocumentStatus;
import com.example.documentservice.repository.ApprovalRegistryRepository;
import com.example.documentservice.service.impl.ApprovalRegistryServiceImpl;
import com.example.documentservice.util.RegistryNumberGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ApprovalRegistryServiceTest {

    @Mock
    private ApprovalRegistryRepository registryRepository;

    @Mock
    private RegistryNumberGenerator numberGenerator;

    @InjectMocks
    private ApprovalRegistryServiceImpl registryService;

    private Document testDocument;

    @BeforeEach
    void setUp() {
        testDocument = Document.builder()
                .id(1L)
                .documentNumber("DOC-20240101-000001")
                .author("Test Author")
                .title("Test Document")
                .status(DocumentStatus.APPROVED)
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now())
                .version(1)
                .build();
    }

    @Test
    void createRegistryEntry_ValidDocument_CreatesRegistryEntry() {

        String approvedBy = "approver-user";
        String registryNumber = "REG-20240101120000-00000001";

        when(numberGenerator.generate()).thenReturn(registryNumber);
        when(registryRepository.existsByRegistryNumber(registryNumber)).thenReturn(false);
        when(registryRepository.save(any(ApprovalRegistry.class))).thenAnswer(invocation -> {
            ApprovalRegistry registry = invocation.getArgument(0);
            registry.setId(100L);
            return registry;
        });

        registryService.createRegistryEntry(testDocument, approvedBy);

        verify(numberGenerator).generate();
        verify(registryRepository).existsByRegistryNumber(registryNumber);
        verify(registryRepository).save(argThat(registry ->
                registry.getDocument().equals(testDocument) &&
                        registry.getApprovedBy().equals(approvedBy) &&
                        registry.getRegistryNumber().equals(registryNumber) &&
                        registry.getApprovedAt() != null &&
                        registry.getCreatedAt() != null
        ));
    }

    @Test
    void createRegistryEntry_DuplicateRegistryNumber_GeneratesNewNumber() {

        String approvedBy = "approver-user";
        String duplicateNumber = "REG-20240101120000-00000001";
        String uniqueNumber = "REG-20240101120000-00000002";

        when(numberGenerator.generate())
                .thenReturn(duplicateNumber)
                .thenReturn(uniqueNumber);
        when(registryRepository.existsByRegistryNumber(duplicateNumber)).thenReturn(true);
        when(registryRepository.existsByRegistryNumber(uniqueNumber)).thenReturn(false);
        when(registryRepository.save(any(ApprovalRegistry.class))).thenReturn(new ApprovalRegistry());

        registryService.createRegistryEntry(testDocument, approvedBy);

        verify(numberGenerator, times(2)).generate();
        verify(registryRepository).existsByRegistryNumber(duplicateNumber);
        verify(registryRepository).existsByRegistryNumber(uniqueNumber);
        verify(registryRepository).save(argThat(registry ->
                registry.getRegistryNumber().equals(uniqueNumber)
        ));
    }

    @Test
    void createRegistryEntry_MaxRetriesExceeded_ThrowsException() {

        String approvedBy = "approver-user";
        String duplicateNumber = "REG-20240101120000-00000001";

        when(numberGenerator.generate()).thenReturn(duplicateNumber);
        when(registryRepository.existsByRegistryNumber(duplicateNumber)).thenReturn(true);

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> registryService.createRegistryEntry(testDocument, approvedBy));

        assertEquals("Failed to generate unique registry number", exception.getMessage());
        verify(numberGenerator, times(10)).generate();
        verify(registryRepository, times(10)).existsByRegistryNumber(duplicateNumber);
        verify(registryRepository, never()).save(any());
    }

    @Test
    void createRegistryEntry_NullDocument_ThrowsException() {

        String approvedBy = "approver-user";

        assertThrows(NullPointerException.class,
                () -> registryService.createRegistryEntry(null, approvedBy));
    }

    @Test
    void createRegistryEntry_EmptyApprovedBy_ThrowsException() {

        String approvedBy = "";

        assertThrows(IllegalArgumentException.class,
                () -> registryService.createRegistryEntry(testDocument, approvedBy));
    }

    @Test
    void createRegistryEntry_NullApprovedBy_ThrowsException() {

        String approvedBy = null;

        assertThrows(NullPointerException.class,
                () -> registryService.createRegistryEntry(testDocument, approvedBy));
    }

    @Test
    void createRegistryEntry_AlreadyHasRegistry_UpdatesRegistry() {

        String approvedBy = "approver-user";
        String registryNumber = "REG-20240101120000-00000001";

        ApprovalRegistry existingRegistry = ApprovalRegistry.builder()
                .id(50L)
                .document(testDocument)
                .approvedBy("old-approver")
                .approvedAt(LocalDateTime.now().minusDays(1))
                .registryNumber("OLD-REG-001")
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();

        testDocument.setApprovalRegistry(existingRegistry);

        when(numberGenerator.generate()).thenReturn(registryNumber);
        when(registryRepository.existsByRegistryNumber(registryNumber)).thenReturn(false);
        when(registryRepository.save(any(ApprovalRegistry.class))).thenAnswer(invocation -> {
            ApprovalRegistry registry = invocation.getArgument(0);
            registry.setId(100L);
            return registry;
        });

        registryService.createRegistryEntry(testDocument, approvedBy);

        verify(registryRepository).save(argThat(registry ->
                registry.getDocument().equals(testDocument) &&
                        registry.getApprovedBy().equals(approvedBy) &&
                        registry.getRegistryNumber().equals(registryNumber)
        ));

        assertNotEquals("OLD-REG-001", testDocument.getApprovalRegistry().getRegistryNumber());
    }

    @Test
    void createRegistryEntry_DocumentNotApproved_StillCreatesRegistry() {

        testDocument.setStatus(DocumentStatus.SUBMITTED);

        String approvedBy = "approver-user";
        String registryNumber = "REG-20240101120000-00000001";

        when(numberGenerator.generate()).thenReturn(registryNumber);
        when(registryRepository.existsByRegistryNumber(registryNumber)).thenReturn(false);
        when(registryRepository.save(any(ApprovalRegistry.class))).thenReturn(new ApprovalRegistry());

        registryService.createRegistryEntry(testDocument, approvedBy);

        verify(registryRepository).save(any(ApprovalRegistry.class));
    }
}
