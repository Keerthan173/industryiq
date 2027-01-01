
package com.industryiq.document.service;

import com.industryiq.common.exception.DuplicateDocumentException;
import com.industryiq.common.exception.ResourceNotFoundException;
import com.industryiq.document.dto.DocumentResponse;
import com.industryiq.document.dto.DocumentUploadRequest;
import com.industryiq.document.entity.Document;
import com.industryiq.document.entity.DocumentChunk;
import com.industryiq.document.entity.DocumentProcessingStatus;
import com.industryiq.document.entity.DocumentRevision;
import com.industryiq.document.entity.DocumentRevisionStatus;
import com.industryiq.document.repository.DocumentChunkEmbeddingRepository;
import com.industryiq.document.repository.DocumentChunkRepository;
import com.industryiq.document.repository.DocumentRepository;
import com.industryiq.document.repository.DocumentRevisionRepository;
import com.industryiq.equipment.repository.EquipmentRepository;
import com.industryiq.rag.service.EmbeddingService;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DocumentServiceTest {

    private DocumentRepository documentRepository;
    private EquipmentRepository equipmentRepository;
    private DocumentRevisionRepository documentRevisionRepository;
    private DocumentChunkRepository documentChunkRepository;
    private DocumentChunkEmbeddingRepository embeddingRepository;
    private EmbeddingService embeddingService;

    private DocumentService documentService;

    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void setUp() {

        documentRepository = mock(DocumentRepository.class);
        documentRevisionRepository = mock(DocumentRevisionRepository.class);
        documentChunkRepository = mock(DocumentChunkRepository.class);
        embeddingRepository = mock(DocumentChunkEmbeddingRepository.class);
        equipmentRepository = mock(EquipmentRepository.class);
        embeddingService = mock(EmbeddingService.class);

        documentService = new DocumentService(
                documentRepository,
                documentRevisionRepository,
                documentChunkRepository,
                embeddingRepository,
                equipmentRepository,
                new PdfTextExtractionService(),
                new TextChunkingService(1000, 200),
                embeddingService,
                "nomic-embed-text",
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

        DocumentUploadRequest request = createRequest();

        when(documentRepository.existsBySha256(anyString()))
                .thenReturn(false);

        when(documentRepository.save(any(Document.class)))
                .thenAnswer(invocation -> {
                    Document document = invocation.getArgument(0);
                    document.setId(UUID.randomUUID());
                    document.setUploadedAt(java.time.Instant.now());
                    return document;
                });

        when(documentRevisionRepository.save(any(DocumentRevision.class)))
                .thenAnswer(invocation -> {
                    DocumentRevision revision = invocation.getArgument(0);
                    revision.setId(UUID.randomUUID());
                    revision.setCreatedAt(java.time.Instant.now());
                    return revision;
                });

        // Simulate database-generated chunk IDs.
        when(documentChunkRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> {
                    List<DocumentChunk> chunks = invocation.getArgument(0);

                    chunks.forEach(chunk ->
                            chunk.setId(UUID.randomUUID()));

                    return chunks;
                });

        // Simulate Nomic returning a 768-dimensional vector.
        when(embeddingService.generateEmbedding(anyString()))
                .thenReturn(Collections.nCopies(768, 0.01));

        DocumentResponse response =
                documentService.uploadDocument(file, request);

        // Verify document response.
        assertNotNull(response.id());
        assertEquals("Industrial Pump Manual", response.title());
        assertEquals("MANUAL", response.documentType());
        assertEquals("Siemens", response.manufacturer());
        assertEquals("SIMOTICS", response.equipmentModel());

        assertEquals(
                DocumentProcessingStatus.COMPLETED,
                response.processingStatus()
        );

        // Verify first revision.
        verify(documentRevisionRepository).save(
                argThat(revision ->
                        revision.getRevision().equals("REV-001")
                                && revision.getRevisionStatus()
                                == DocumentRevisionStatus.CURRENT
                )
        );

        // Verify chunks were persisted.
        ArgumentCaptor<List<DocumentChunk>> chunkCaptor =
                ArgumentCaptor.forClass(List.class);

        verify(documentChunkRepository).saveAllAndFlush(chunkCaptor.capture());

        List<DocumentChunk> savedChunks = chunkCaptor.getValue();

        assertEquals(1, savedChunks.size());

        DocumentChunk chunk = savedChunks.get(0);

        assertNotNull(chunk.getId());
        assertNotNull(chunk.getDocument());
        assertNotNull(chunk.getRevision());
        assertEquals(1, chunk.getPageStart());
        assertEquals(1, chunk.getPageEnd());
        assertEquals(0, chunk.getChunkIndex());
        assertEquals("FIXED_SIZE", chunk.getChunkingStrategy());
        assertTrue(chunk.getContent().contains("Industrial Pump Manual"));

        // Verify embedding generation and persistence.
        verify(embeddingService, times(1))
                .generateEmbedding(anyString());

        verify(embeddingRepository, times(1))
                .updateEmbedding(
                        any(UUID.class),
                        argThat(embedding -> embedding.size() == 768),
                        eq("nomic-embed-text")
                );

        // Verify original PDF was saved.
        ArgumentCaptor<Document> documentCaptor =
                ArgumentCaptor.forClass(Document.class);

        verify(documentRepository).save(documentCaptor.capture());

        Document savedDocument = documentCaptor.getValue();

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

        assertThrows(
                IllegalArgumentException.class,
                () -> documentService.uploadDocument(file, createRequest())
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

        assertThrows(
                IllegalArgumentException.class,
                () -> documentService.uploadDocument(file, createRequest())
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

        when(documentRepository.existsBySha256(anyString()))
                .thenReturn(true);

        assertThrows(
                DuplicateDocumentException.class,
                () -> documentService.uploadDocument(file, createRequest())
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

        when(documentRepository.existsBySha256(anyString()))
                .thenReturn(false);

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
        assertEquals(
                "Industrial Pump Manual",
                responses.get(0).title()
        );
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
    void deleteDocumentShouldDeleteFileAndDatabaseRecord()
            throws IOException {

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
             ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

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
