package com.industryiq.equipment.service;

import com.industryiq.common.exception.ResourceNotFoundException;
import com.industryiq.equipment.dto.CreateEquipmentRequest;
import com.industryiq.equipment.dto.EquipmentResponse;
import com.industryiq.equipment.entity.Equipment;
import com.industryiq.equipment.repository.EquipmentRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;

    public EquipmentService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    // Create equipment
    public EquipmentResponse createEquipment(CreateEquipmentRequest request) {

        Equipment equipment = new Equipment();

        equipment.setName(request.name());
        equipment.setManufacturer(request.manufacturer());
        equipment.setModelNumber(request.modelNumber());
        equipment.setCategory(request.category());
        equipment.setDescription(request.description());
        equipment.setInstallationLocation(request.installationLocation());

        Equipment savedEquipment = equipmentRepository.save(equipment);     // Saves the entity into PostgreSQL

        return mapToResponse(savedEquipment);
    }

    // Get all equipment
    public List<EquipmentResponse> getAllEquipment() {

        return equipmentRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Get equipment by ID
    public EquipmentResponse getEquipmentById(UUID id) {

        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Equipment not found with ID: " + id
                        ));

        return mapToResponse(equipment);
    }

    // Delete equipment by ID
    public void deleteEquipment(UUID id) {

        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Equipment not found with ID: " + id
                        ));

        equipmentRepository.delete(equipment);
    }




    // Convert entity to response DTO
    private EquipmentResponse mapToResponse(Equipment equipment) {

        return new EquipmentResponse(
                equipment.getId(),
                equipment.getName(),
                equipment.getManufacturer(),
                equipment.getModelNumber(),
                equipment.getCategory(),
                equipment.getDescription(),
                equipment.getInstallationLocation(),
                equipment.getCreatedAt(),
                equipment.getUpdatedAt()
        );
    }
}