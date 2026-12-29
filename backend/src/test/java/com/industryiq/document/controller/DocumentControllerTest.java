
package com.industryiq.document.controller;

import com.industryiq.common.exception.DuplicateDocumentException;
import com.industryiq.common.exception.ResourceNotFoundException;
import com.industryiq.document.dto.DocumentResponse;
import com.industryiq.document.entity.DocumentProcessingStatus;
import com.industryiq.document.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    private final UUID documentId = UUID.randomUUID();

    private DocumentResponse createResponse() {
        return new DocumentResponse(
                documentId,
                null,
                "Industrial Pump Manual",
                "MANUAL",
                "Siemens",
                "SIMOTICS",
                DocumentProcessingStatus.UPLOADED,
                Instant.now()
        );
    }

    @Test
    void uploadDocumentShouldReturnCreated() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pump-manual.pdf",
                "application/pdf",
                "sample PDF content".getBytes()
        );

        when(documentService.uploadDocument(
                any(),
                any()
        )).thenReturn(createResponse());

        mockMvc.perform(multipart("/api/documents")
                        .file(file)
                        .param("title", "Industrial Pump Manual")
                        .param("documentType", "MANUAL")
                        .param("manufacturer", "Siemens")
                        .param("equipmentModel", "SIMOTICS"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(documentId.toString()))
                .andExpect(jsonPath("$.title")
                        .value("Industrial Pump Manual"))
                .andExpect(jsonPath("$.documentType").value("MANUAL"));

        verify(documentService).uploadDocument(any(), any());
    }

    @Test
    void getAllDocumentsShouldReturnList() throws Exception {

        when(documentService.getAllDocuments())
                .thenReturn(List.of(createResponse()));

        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title")
                        .value("Industrial Pump Manual"));
    }

    @Test
    void getDocumentByIdShouldReturnDocument() throws Exception {

        when(documentService.getDocumentById(documentId))
                .thenReturn(createResponse());

        mockMvc.perform(get("/api/documents/{id}", documentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(documentId.toString()))
                .andExpect(jsonPath("$.title")
                        .value("Industrial Pump Manual"));
    }

    @Test
    void getDocumentByIdShouldReturnNotFound() throws Exception {

        when(documentService.getDocumentById(documentId))
                .thenThrow(new ResourceNotFoundException(
                        "Document not found with id: " + documentId
                ));

        mockMvc.perform(get("/api/documents/{id}", documentId))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteDocumentShouldReturnNoContent() throws Exception {

        doNothing().when(documentService).deleteDocument(documentId);

        mockMvc.perform(delete("/api/documents/{id}", documentId))
                .andExpect(status().isNoContent());

        verify(documentService).deleteDocument(documentId);
    }

    @Test
    void uploadDuplicateDocumentShouldReturnConflict() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pump-manual.pdf",
                "application/pdf",
                "sample PDF content".getBytes()
        );

        when(documentService.uploadDocument(any(), any()))
                .thenThrow(new DuplicateDocumentException(
                        "Document already exists"
                ));

        mockMvc.perform(multipart("/api/documents")
                        .file(file)
                        .param("title", "Industrial Pump Manual")
                        .param("documentType", "MANUAL")
                        .param("manufacturer", "Siemens")
                        .param("equipmentModel", "SIMOTICS"))
                .andExpect(status().isConflict());
    }
}
