package com.industryiq.document.repository;

import com.industryiq.document.entity.DocumentRevision;
import com.industryiq.document.entity.DocumentRevisionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DocumentRevisionRepository
        extends JpaRepository<DocumentRevision, UUID> {

    Optional<DocumentRevision> findByDocumentIdAndRevision(
            UUID documentId,
            String revision
    );

    Optional<DocumentRevision> findByDocumentIdAndRevisionStatus(
            UUID documentId,
            DocumentRevisionStatus revisionStatus
    );

    boolean existsByDocumentIdAndRevision(
            UUID documentId,
            String revision
    );
}
