package com.industryiq.document.entity;

import com.industryiq.equipment.entity.Equipment;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "documents")
@Getter
@Setter
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // One equipment item can have multiple documents.
    // Multiple documents can reference the same equipment.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    @Column(name = "title", nullable = false, length = 240)
    private String title;

    @Column(name = "document_type", nullable = false, length = 80)
    private String documentType;

    @Column(name = "manufacturer", length = 160)
    private String manufacturer;

    @Column(name = "equipment_model", length = 120)
    private String equipmentModel;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;      // File location/reference → storage_key in PostgreSQL

    @Column(name = "sha256", nullable = false, unique = true, length = 64)
    private String sha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 20)
    private DocumentProcessingStatus processingStatus =
            DocumentProcessingStatus.UPLOADED;

    @Column(name = "processing_error")
    private String processingError;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;
}
