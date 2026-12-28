package com.industryiq.equipment.controller;

import com.industryiq.equipment.dto.CreateEquipmentRequest;
import com.industryiq.equipment.dto.EquipmentResponse;
import com.industryiq.equipment.service.EquipmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/equipment")
public class EquipmentController {

    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    // Create equipment
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EquipmentResponse createEquipment(
            @Valid @RequestBody CreateEquipmentRequest request) {

        return equipmentService.createEquipment(request);
    }

    // Get all equipment
    @GetMapping
    public List<EquipmentResponse> getAllEquipment() {

        return equipmentService.getAllEquipment();
    }

    // Get equipment by ID
    @GetMapping("/{id}")
    public EquipmentResponse getEquipmentById(@PathVariable UUID id) {

        return equipmentService.getEquipmentById(id);
    }

    // Delete equipment
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEquipment(@PathVariable UUID id) {

        equipmentService.deleteEquipment(id);
    }
}