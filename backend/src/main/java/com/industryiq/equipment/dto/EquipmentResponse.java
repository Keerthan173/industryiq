package com.industryiq.equipment.dto;

import java.time.Instant;
import java.util.UUID;

public record EquipmentResponse(
        UUID id,
        String name,
        String manufacturer,
        String modelNumber,
        String category,
        String description,
        String installationLocation,
        Instant createdAt,
        Instant updatedAt
) {
}