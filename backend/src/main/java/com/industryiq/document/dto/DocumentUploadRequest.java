package com.industryiq.document.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record DocumentUploadRequest(

        // equipmentId is optional because some documents may be general industrial reference documents rather than equipment-specific.
        UUID equipmentId,

        @NotBlank(message = "Document title is required")
        @Size(max = 240)
        String title,

        @NotBlank(message = "Document type is required")
        @Size(max = 80)
        String documentType,

        @Size(max = 160)
        String manufacturer,

        @Size(max = 120)
        String equipmentModel

) {
}
