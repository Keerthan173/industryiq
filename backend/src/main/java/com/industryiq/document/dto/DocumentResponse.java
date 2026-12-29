package com.industryiq.document.dto;

import com.industryiq.document.entity.DocumentProcessingStatus;

import java.time.Instant;
import java.util.UUID;

// This represents the information returned after successfully uploading a document.
public record DocumentResponse(

        UUID id,
        UUID equipmentId,
        String title,
        String documentType,
        String manufacturer,
        String equipmentModel,
        DocumentProcessingStatus processingStatus,
        Instant uploadedAt

) {
}
