
package com.industryiq.document.service;

import com.industryiq.common.exception.DuplicateDocumentException;
import com.industryiq.common.exception.ResourceNotFoundException;
import com.industryiq.document.dto.DocumentResponse;
import com.industryiq.document.dto.DocumentUploadRequest;
import com.industryiq.document.entity.Document;
import com.industryiq.document.entity.DocumentProcessingStatus;
import com.industryiq.document.repository.DocumentRepository;
import com.industryiq.equipment.entity.Equipment;
import com.industryiq.equipment.repository.EquipmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DocumentServiceTest {

    private DocumentRepository documentRepository;
    private EquipmentRepository equipmentRepository;
    private DocumentService documentService;

    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void setUp() {
        documentRepository = mock(DocumentRepository.class);
        equipmentRepository = mock(EquipmentRepository.class);

        documentService = new DocumentService(
                documentRepository,
                equipmentRepository,
                temporaryDirectory.toString()
        );
    }

    @Test
    void uploadDocumentSuccessfully() throws IOException {

        byte[] pdfBytes = createValidPdf();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pump-manual.pdf",
                "application/pdf",
                pdfBytes
        );

        DocumentUploadRequest request = new DocumentUploadRequest(
                null,
                "Industrial Pump Manual",
                "MANUAL",
                "Siemens",
                "SIMOTICS"
        );

        when(documentRepository.existsBySha256(any())).thenReturn(false);

        when(documentRepository.save(any(Document.class)))
                .thenAnswer(invocation -> {
                    Document document = invocation.getArgument(0);

                    // Simulate the ID and timestamp generated during database persistence.
                    document.setId(UUID.randomUUID());
                    document.setUploadedAt(java.time.Instant.now());

                    return document;
                });

        DocumentResponse response =
                documentService.uploadDocument(file, request);

        assertNotNull(response.id());
        assertEquals("Industrial Pump Manual", response.title());
        assertEquals("MANUAL", response.documentType());
        assertEquals("Siemens", response.manufacturer());
        assertEquals("SIMOTICS", response.equipmentModel());
        assertEquals(DocumentProcessingStatus.UPLOADED,
                response.processingStatus());

        verify(documentRepository).save(any(Document.class));

        ArgumentCaptor<Document> captor =
                ArgumentCaptor.forClass(Document.class);

        verify(documentRepository).save(captor.capture());

        Document savedDocument = captor.getValue();

        assertTrue(Files.exists(
                temporaryDirectory.resolve(savedDocument.getStorageKey())
        ));
    }

    @Test
    void uploadDocumentShouldRejectEmptyFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        DocumentUploadRequest request = createRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> documentService.uploadDocument(file, request)
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void uploadDocumentShouldRejectInvalidPdf() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "invalid.pdf",
                "application/pdf",
                "This is not a PDF".getBytes()
        );

        DocumentUploadRequest request = createRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> documentService.uploadDocument(file, request)
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void uploadDocumentShouldRejectDuplicateFile() throws IOException {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pump-manual.pdf",
                "application/pdf",
                createValidPdf()
        );

        DocumentUploadRequest request = createRequest();

        when(documentRepository.existsBySha256(any())).thenReturn(true);

        assertThrows(
                DuplicateDocumentException.class,
                () -> documentService.uploadDocument(file, request)
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void uploadDocumentShouldRejectUnknownEquipment() throws IOException {

        UUID equipmentId = UUID.randomUUID();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pump-manual.pdf",
                "application/pdf",
                createValidPdf()
        );

        DocumentUploadRequest request = new DocumentUploadRequest(
                equipmentId,
                "Pump Manual",
                "MANUAL",
                "Siemens",
                "SIMOTICS"
        );

        when(documentRepository.existsBySha256(any())).thenReturn(false);
        when(equipmentRepository.findById(equipmentId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> documentService.uploadDocument(file, request)
        );

        verify(documentRepository, never()).save(any());
    }

    @Test
    void getAllDocumentsShouldReturnDocuments() {

        Document document = createDocument();

        when(documentRepository.findAll())
                .thenReturn(List.of(document));

        List<DocumentResponse> responses =
                documentService.getAllDocuments();

        assertEquals(1, responses.size());
        assertEquals("Industrial Pump Manual", responses.get(0).title());
    }

    @Test
    void getDocumentByIdShouldReturnDocument() {

        UUID id = UUID.randomUUID();
        Document document = createDocument();
        document.setId(id);

        when(documentRepository.findById(id))
                .thenReturn(Optional.of(document));

        DocumentResponse response =
                documentService.getDocumentById(id);

        assertEquals(id, response.id());
        assertEquals("Industrial Pump Manual", response.title());
    }

    @Test
    void getDocumentByIdShouldThrowWhenNotFound() {

        UUID id = UUID.randomUUID();

        when(documentRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> documentService.getDocumentById(id)
        );
    }

    @Test
    void deleteDocumentShouldDeleteFileAndDatabaseRecord() throws IOException {

        UUID id = UUID.randomUUID();
        String storageKey = UUID.randomUUID() + ".pdf";

        Document document = createDocument();
        document.setId(id);
        document.setStorageKey(storageKey);

        Path pdfPath = temporaryDirectory.resolve(storageKey);
        Files.write(pdfPath, createValidPdf());

        when(documentRepository.findById(id))
                .thenReturn(Optional.of(document));

        documentService.deleteDocument(id);

        assertFalse(Files.exists(pdfPath));
        verify(documentRepository).delete(document);
    }

    @Test
    void deleteDocumentShouldThrowWhenNotFound() {

        UUID id = UUID.randomUUID();

        when(documentRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> documentService.deleteDocument(id)
        );

        verify(documentRepository, never()).delete(any());
    }

    private DocumentUploadRequest createRequest() {
        return new DocumentUploadRequest(
                null,
                "Industrial Pump Manual",
                "MANUAL",
                "Siemens",
                "SIMOTICS"
        );
    }

    private Document createDocument() {
        Document document = new Document();
        document.setId(UUID.randomUUID());
        document.setTitle("Industrial Pump Manual");
        document.setDocumentType("MANUAL");
        document.setManufacturer("Siemens");
        document.setEquipmentModel("SIMOTICS");
        document.setStorageKey(UUID.randomUUID() + ".pdf");
        document.setSha256("a".repeat(64));
        document.setProcessingStatus(DocumentProcessingStatus.UPLOADED);
        document.setUploadedAt(java.time.Instant.now());
        return document;
    }

    private byte[] createValidPdf() throws IOException {

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream contentStream =
                         new PDPageContentStream(document, page)) {

                contentStream.beginText();
                contentStream.setFont(
                        new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        12
                );
                contentStream.newLineAtOffset(50, 750);
                contentStream.showText("Industrial Pump Manual");
                contentStream.endText();
            }

            document.save(outputStream);
            return outputStream.toByteArray();
        }
    }
}
