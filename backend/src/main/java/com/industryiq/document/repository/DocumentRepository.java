package com.industryiq.document.repository;

import com.industryiq.document.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    // Find a document using its SHA-256 checksum
    Optional<Document> findBySha256(String sha256);

    // Check whether a document with this checksum already exists
    // Even if the filename changes, the SHA-256 checksum of identical file contents will remain the same
    boolean existsBySha256(String sha256);
}
