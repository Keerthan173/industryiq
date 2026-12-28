
package com.industryiq.equipment.controller;

import com.industryiq.common.exception.ResourceNotFoundException;
import com.industryiq.equipment.dto.CreateEquipmentRequest;
import com.industryiq.equipment.dto.EquipmentResponse;
import com.industryiq.equipment.service.EquipmentService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EquipmentController.class)
class EquipmentControllerTest {

    @Autowired
    private MockMvc mockMvc;    // MockMvc simulates HTTP requests

    @Autowired
    private ObjectMapper objectMapper;  // converts Java objects into JSON and JSON into Java objects

    @MockitoBean
    private EquipmentService equipmentService;

    // Test 1: Create equipment successfully
    @Test
    void createEquipment_shouldReturnCreatedResponse() throws Exception {

        CreateEquipmentRequest request = new CreateEquipmentRequest(
                "Industrial Pump",
                "ABC Industries",
                "P-100",
                "Pump",
                "Centrifugal water pump",
                "Factory A"
        );

        UUID equipmentId = UUID.randomUUID();

        EquipmentResponse response = new EquipmentResponse(
                equipmentId,
                "Industrial Pump",
                "ABC Industries",
                "P-100",
                "Pump",
                "Centrifugal water pump",
                "Factory A",
                null,
                null
        );

        when(equipmentService.createEquipment(any(CreateEquipmentRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/equipment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(equipmentId.toString()))
                .andExpect(jsonPath("$.name").value("Industrial Pump"))
                .andExpect(jsonPath("$.manufacturer").value("ABC Industries"));
    }

    // Test 2: Get all equipment
    @Test
    void getAllEquipment_shouldReturnEquipmentList() throws Exception {

        EquipmentResponse equipment = createEquipmentResponse();

        when(equipmentService.getAllEquipment())
                .thenReturn(List.of(equipment));

        mockMvc.perform(get("/api/equipment"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Industrial Pump"))
                .andExpect(jsonPath("$[0].manufacturer").value("ABC Industries"))
                .andExpect(jsonPath("$[0].modelNumber").value("P-100"));
    }

    // Test 3: Get equipment by ID
    @Test
    void getEquipmentById_shouldReturnEquipment() throws Exception {

        UUID equipmentId = UUID.randomUUID();

        EquipmentResponse response = new EquipmentResponse(
                equipmentId,
                "Industrial Pump",
                "ABC Industries",
                "P-100",
                "Pump",
                "Centrifugal water pump",
                "Factory A",
                null,
                null
        );

        when(equipmentService.getEquipmentById(equipmentId))
                .thenReturn(response);

        mockMvc.perform(get("/api/equipment/{id}", equipmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(equipmentId.toString()))
                .andExpect(jsonPath("$.name").value("Industrial Pump"));
    }

    // Test 4: Get equipment by ID when not found
    @Test
    void getEquipmentById_shouldReturnNotFound() throws Exception {

        UUID equipmentId = UUID.randomUUID();

        when(equipmentService.getEquipmentById(equipmentId))
                .thenThrow(new ResourceNotFoundException(
                        "Equipment not found with ID: " + equipmentId
                ));

        mockMvc.perform(get("/api/equipment/{id}", equipmentId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Equipment not found with ID: " + equipmentId));
    }

    // Test 5: Delete equipment successfully
    @Test
    void deleteEquipment_shouldReturnNoContent() throws Exception {

        UUID equipmentId = UUID.randomUUID();

        mockMvc.perform(delete("/api/equipment/{id}", equipmentId))
                .andExpect(status().isNoContent());     // Verifies the controller's response
    }

    // Test 6: Invalid request should return Bad Request
    @Test
    void createEquipment_shouldReturnBadRequestForInvalidRequest() throws Exception {

        CreateEquipmentRequest request = new CreateEquipmentRequest(
                "",
                "ABC Industries",
                "P-100",
                "Pump",
                "Centrifugal water pump",
                "Factory A"
        );

        mockMvc.perform(post("/api/equipment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.name")
                        .value("Equipment name is required"));
    }

    // Reusable test response
    private EquipmentResponse createEquipmentResponse() {

        return new EquipmentResponse(
                UUID.randomUUID(),
                "Industrial Pump",
                "ABC Industries",
                "P-100",
                "Pump",
                "Centrifugal water pump",
                "Factory A",
                null,
                null
        );
    }
}
