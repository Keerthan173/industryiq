package com.industryiq.document.service;

import com.industryiq.common.exception.DuplicateDocumentException;
import com.industryiq.common.exception.ResourceNotFoundException;
import com.industryiq.document.dto.DocumentResponse;
import com.industryiq.document.dto.DocumentUploadRequest;
import com.industryiq.document.entity.*;
import com.industryiq.document.repository.DocumentChunkRepository;
import com.industryiq.document.repository.DocumentRepository;
import com.industryiq.document.repository.DocumentRevisionRepository;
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
    private DocumentRevisionRepository documentRevisionRepository;
    private DocumentChunkRepository documentChunkRepository;

    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void setUp() {
        documentRepository = mock(DocumentRepository.class);
        documentRevisionRepository = mock(DocumentRevisionRepository.class);
        documentChunkRepository = mock(DocumentChunkRepository.class);
        equipmentRepository = mock(EquipmentRepository.class);

        documentService = new DocumentService(
                documentRepository,
                documentRevisionRepository,
                documentChunkRepository,
                equipmentRepository,
                new PdfTextExtractionService(),
                new TextChunkingService(1000, 200),
                temporaryDirectory.toString()
        );
    }

    @Test
    void uploadDocumentSuccessfully() throws IOException {

        // 1. Create a valid sample PDF.
        byte[] pdfBytes = createValidPdf();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "pump-manual.pdf",
                "application/pdf",
                pdfBytes
        );

        // 2. Prepare upload request.
        DocumentUploadRequest request = new DocumentUploadRequest(
                null,
                "Industrial Pump Manual",
                "MANUAL",
                "Siemens",
                "SIMOTICS"
        );

        // 3. Mock duplicate check.
        when(documentRepository.existsBySha256(any()))
                .thenReturn(false);

        // 4. Mock document persistence.
        when(documentRepository.save(any(Document.class)))
                .thenAnswer(invocation -> {
                    Document document = invocation.getArgument(0);

                    // Simulate database-generated values.
                    document.setId(UUID.randomUUID());
                    document.setUploadedAt(java.time.Instant.now());

                    return document;
                });

        // 5. Mock revision persistence.
        when(documentRevisionRepository.save(any(DocumentRevision.class)))
                .thenAnswer(invocation -> {
                    DocumentRevision revision = invocation.getArgument(0);

                    revision.setId(UUID.randomUUID());
                    revision.setCreatedAt(java.time.Instant.now());

                    return revision;
                });

        // 6. Execute document upload.
        DocumentResponse response =
                documentService.uploadDocument(file, request);

        // 7. Verify document response.
        assertNotNull(response.id());
        assertEquals("Industrial Pump Manual", response.title());
        assertEquals("MANUAL", response.documentType());
        assertEquals("Siemens", response.manufacturer());
        assertEquals("SIMOTICS", response.equipmentModel());
        assertEquals(
                DocumentProcessingStatus.UPLOADED,
                response.processingStatus()
        );

        // 8. Verify first revision was created.
        verify(documentRevisionRepository).save(
                argThat(revision ->
                        revision.getRevision().equals("REV-001")
                                && revision.getRevisionStatus()
                                == DocumentRevisionStatus.CURRENT
                )
        );

        // 9. Verify chunks were saved.
        verify(documentChunkRepository).saveAll(
                argThat(chunks -> {
                    if (chunks == null || !chunks.iterator().hasNext()) {
                        return false;
                    }

                    DocumentChunk chunk = chunks.iterator().next();

                    return chunk.getDocument() != null
                            && chunk.getPageStart() == 1
                            && chunk.getPageEnd() == 1
                            && chunk.getChunkIndex() == 0
                            && "FIXED_SIZE".equals(chunk.getChunkingStrategy())
                            && chunk.getContent().contains(
                            "Industrial Pump Manual"
                    );
                })
        );

        // 10. Verify the original PDF was saved.
        ArgumentCaptor<Document> captor =
                ArgumentCaptor.forClass(Document.class);

        verify(documentRepository).save(captor.capture());

        Document savedDocument = captor.getValue();

        assertTrue(
                Files.exists(
                        temporaryDirectory.resolve(
                                savedDocument.getStorageKey()
                        )
                )
        );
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
