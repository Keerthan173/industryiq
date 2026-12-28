package com.industryiq.equipment.service;

import com.industryiq.equipment.repository.EquipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import com.industryiq.equipment.dto.CreateEquipmentRequest;
import com.industryiq.equipment.dto.EquipmentResponse;
import com.industryiq.equipment.entity.Equipment;
import com.industryiq.common.exception.ResourceNotFoundException;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import java.util.Optional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;

class EquipmentServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @InjectMocks
    private EquipmentService equipmentService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void createEquipment_shouldReturnSavedEquipment() {

        // Arrange: Prepare the request
        CreateEquipmentRequest request = new CreateEquipmentRequest(
                "Industrial Pump",
                "ABC Industries",
                "P-100",
                "Pump",
                "Centrifugal water pump",
                "Factory A"
        );

        UUID equipmentId = UUID.randomUUID();

        // Create the expected saved entity
        Equipment savedEquipment = new Equipment();
        savedEquipment.setId(equipmentId);
        savedEquipment.setName("Industrial Pump");
        savedEquipment.setManufacturer("ABC Industries");
        savedEquipment.setModelNumber("P-100");
        savedEquipment.setCategory("Pump");
        savedEquipment.setDescription("Centrifugal water pump");
        savedEquipment.setInstallationLocation("Factory A");

        // Act: Mock repository save operation
        when(equipmentRepository.save(any(Equipment.class)))
                .thenReturn(savedEquipment);

        EquipmentResponse response = equipmentService.createEquipment(request);

        // Assert: Verify the returned response
        assertEquals(equipmentId, response.id());
        assertEquals("Industrial Pump", response.name());
        assertEquals("ABC Industries", response.manufacturer());
        assertEquals("P-100", response.modelNumber());
        assertEquals("Pump", response.category());
    }



    @Test
    void getEquipmentById_shouldThrowExceptionWhenEquipmentNotFound() {

        // Arrange
        UUID equipmentId = UUID.randomUUID();

        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.empty());

        // Act and Assert
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> equipmentService.getEquipmentById(equipmentId)
        );

        assertEquals(
                "Equipment not found with ID: " + equipmentId,
                exception.getMessage()
        );
    }



    @Test
    void getAllEquipment_shouldReturnEquipmentList() {

        // Arrange
        Equipment equipment = new Equipment();
        equipment.setId(UUID.randomUUID());
        equipment.setName("Industrial Pump");
        equipment.setManufacturer("ABC Industries");
        equipment.setModelNumber("P-100");
        equipment.setCategory("Pump");

        when(equipmentRepository.findAll())
                .thenReturn(List.of(equipment));

        // Act
        List<EquipmentResponse> response = equipmentService.getAllEquipment();

        // Assert
        assertEquals(1, response.size());
        assertEquals("Industrial Pump", response.get(0).name());
        assertEquals("P-100", response.get(0).modelNumber());
    }




    @Test
    void deleteEquipment_shouldDeleteExistingEquipment() {

        // Arrange
        UUID equipmentId = UUID.randomUUID();

        Equipment equipment = new Equipment();
        equipment.setId(equipmentId);

        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.of(equipment));

        // Act
        equipmentService.deleteEquipment(equipmentId);

        // Assert
        verify(equipmentRepository, times(1)).delete(equipment);
    }
}