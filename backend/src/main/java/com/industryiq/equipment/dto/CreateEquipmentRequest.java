package com.industryiq.equipment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEquipmentRequest(

        @NotBlank(message = "Equipment name is required")
        @Size(max = 255)
        String name,

        @NotBlank(message = "Manufacturer is required")
        @Size(max = 255)
        String manufacturer,

        @NotBlank(message = "Model number is required")
        @Size(max = 255)
        String modelNumber,

        @NotBlank(message = "Category is required")
        @Size(max = 100)
        String category,

        String description,

        @Size(max = 255)
        String installationLocation
) {
}