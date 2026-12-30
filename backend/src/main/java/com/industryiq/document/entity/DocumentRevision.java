package com.industryiq.document.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "document_revisions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_document_revision",
                        columnNames = {"document_id", "revision"}
                )
        }
)
@Getter
@Setter
public class DocumentRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    @Column(name = "revision", nullable = false, length = 80)
    private String revision;

    @Column(name = "effective_date")
    private LocalDate effectiveDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "revision_status", nullable = false, length = 20)
    private DocumentRevisionStatus revisionStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supersedes_revision_id")
    private DocumentRevision supersedesRevision;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
