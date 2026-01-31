package com.example.documentservice.repository;

import com.example.documentservice.entity.ApprovalRegistry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ApprovalRegistryRepository extends JpaRepository<ApprovalRegistry, Long> {
    Optional<ApprovalRegistry> findByDocumentId(Long documentId);

    boolean existsByRegistryNumber(String registryNumber);
}
