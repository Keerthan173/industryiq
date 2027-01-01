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
import com.industryiq.equipment.entity.Equipment;
import com.industryiq.equipment.repository.EquipmentRepository;
import com.industryiq.rag.service.EmbeddingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentService {

    private static final String CHUNKING_STRATEGY = "FIXED_SIZE";

    private final DocumentRepository documentRepository;
    private final DocumentRevisionRepository documentRevisionRepository;
    private final DocumentChunkRepository documentChunkRepository;
    private final DocumentChunkEmbeddingRepository embeddingRepository;
    private final EquipmentRepository equipmentRepository;
    private final PdfTextExtractionService pdfTextExtractionService;
    private final TextChunkingService textChunkingService;
    private final EmbeddingService embeddingService;
    private final String embeddingModelName;
    private final Path storageLocation;

    public DocumentService(
            DocumentRepository documentRepository,
            DocumentRevisionRepository documentRevisionRepository,
            DocumentChunkRepository documentChunkRepository,
            DocumentChunkEmbeddingRepository embeddingRepository,
            EquipmentRepository equipmentRepository,
            PdfTextExtractionService pdfTextExtractionService,
            TextChunkingService textChunkingService,
            EmbeddingService embeddingService,
            @Value("${spring.ai.ollama.embedding.options.model:nomic-embed-text}")
            String embeddingModelName,
            @Value("${industryiq.storage.documents-location}")
            String storageLocation) {

        this.documentRepository = documentRepository;
        this.documentRevisionRepository = documentRevisionRepository;
        this.documentChunkRepository = documentChunkRepository;
        this.embeddingRepository = embeddingRepository;
        this.equipmentRepository = equipmentRepository;
        this.pdfTextExtractionService = pdfTextExtractionService;
        this.textChunkingService = textChunkingService;
        this.embeddingService = embeddingService;
        this.embeddingModelName = embeddingModelName;

        this.storageLocation = Path.of(storageLocation)
                .toAbsolutePath()
                .normalize();
    }

    @Transactional
    public DocumentResponse uploadDocument(
            MultipartFile file,
            DocumentUploadRequest request) {

        // 1. Validate uploaded file.
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload a non-empty PDF file.");
        }

        // 2. Read file bytes.
        byte[] fileBytes;

        try {
            fileBytes = file.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Unable to read the uploaded file.", exception);
        }

        // 3. Extract PDF text page by page.
        List<PdfTextExtractionService.ExtractedPage> extractedPages;

        try {
            extractedPages =
                    pdfTextExtractionService.extractPages(fileBytes);
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "The uploaded file is not a valid PDF.", exception);
        }

        // 4. Calculate checksum.
        String sha256 = calculateSha256(fileBytes);

        // 5. Prevent duplicate uploads.
        if (documentRepository.existsBySha256(sha256)) {
            throw new DuplicateDocumentException(
                    "This document has already been uploaded.");
        }

        // 6. Find linked equipment.
        Equipment equipment = null;

        if (request.equipmentId() != null) {
            equipment = equipmentRepository.findById(request.equipmentId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Equipment not found with ID: "
                                    + request.equipmentId()));
        }

        // 7. Generate safe storage filename.
        String storageKey = UUID.randomUUID() + ".pdf";

        Path destination = storageLocation.resolve(storageKey).normalize();

        if (!destination.startsWith(storageLocation)) {
            throw new IllegalArgumentException(
                    "Invalid document storage path.");
        }

        // 8. Save original PDF.
        try {
            Files.createDirectories(storageLocation);
            Files.write(destination, fileBytes);
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Unable to save the uploaded PDF.", exception);
        }

        try {
            // 9. Save document metadata.
            Document document = new Document();

            document.setEquipment(equipment);
            document.setTitle(request.title().trim());
            document.setDocumentType(request.documentType().trim());
            document.setManufacturer(request.manufacturer());
            document.setEquipmentModel(request.equipmentModel());
            document.setStorageKey(storageKey);
            document.setSha256(sha256);
            document.setProcessingStatus(
                    DocumentProcessingStatus.UPLOADED);
            document.setRetryCount(0);

            Document savedDocument = documentRepository.save(document);

            // 10. Create the first document revision.
            DocumentRevision revision = new DocumentRevision();

            revision.setDocument(savedDocument);
            revision.setRevision("REV-001");
            revision.setRevisionStatus(
                    DocumentRevisionStatus.CURRENT);

            DocumentRevision savedRevision =
                    documentRevisionRepository.save(revision);

            // 11. Split extracted pages into smaller text chunks.
            List<TextChunkingService.TextChunk> textChunks =
                    textChunkingService.chunkPages(extractedPages);

            // 12. Convert text chunks into database entities.
            List<DocumentChunk> documentChunks = new ArrayList<>();

            for (int index = 0; index < textChunks.size(); index++) {

                TextChunkingService.TextChunk textChunk =
                        textChunks.get(index);

                DocumentChunk chunk = new DocumentChunk();

                chunk.setDocument(savedDocument);
                chunk.setRevision(savedRevision);

                chunk.setEquipmentId(
                        equipment == null ? null : equipment.getId());

                chunk.setPageStart(textChunk.pageNumber());
                chunk.setPageEnd(textChunk.pageNumber());
                chunk.setChunkIndex(index);
                chunk.setChunkingStrategy(CHUNKING_STRATEGY);
                chunk.setContent(textChunk.content());

                documentChunks.add(chunk);
            }

            // 13. Save chunks and generate their embeddings.
            if (!documentChunks.isEmpty()) {

                List<DocumentChunk> savedChunks =
                        documentChunkRepository.saveAllAndFlush(documentChunks);

                for (DocumentChunk chunk : savedChunks) {

                    // Generate a vector from the chunk's text.
                    List<Double> embedding =
                            embeddingService.generateEmbedding(
                                    chunk.getContent());

                    // Store the vector in PostgreSQL.
                    embeddingRepository.updateEmbedding(
                            chunk.getId(),
                            embedding,
                            embeddingModelName
                    );
                }
            }

            // 14. Mark document processing as completed.
            savedDocument.setProcessingStatus(
                    DocumentProcessingStatus.COMPLETED
            );

            return mapToResponse(savedDocument);

        } catch (RuntimeException exception) {

            // Remove the PDF if processing fails.
            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }



    private String calculateSha256(byte[] fileBytes) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(fileBytes));

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable.", exception);
        }
    }

    private DocumentResponse mapToResponse(Document document) {

        UUID equipmentId = document.getEquipment() == null
                ? null
                : document.getEquipment().getId();

        return new DocumentResponse(
                document.getId(),
                equipmentId,
                document.getTitle(),
                document.getDocumentType(),
                document.getManufacturer(),
                document.getEquipmentModel(),
                document.getProcessingStatus(),
                document.getUploadedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> getAllDocuments() {

        return documentRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse getDocumentById(UUID id) {

        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document not found with ID: " + id));

        return mapToResponse(document);
    }

    @Transactional
    public void deleteDocument(UUID id) {

        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document not found with ID: " + id));

        Path filePath = storageLocation.resolve(
                document.getStorageKey()).normalize();

        if (!filePath.startsWith(storageLocation)) {
            throw new IllegalStateException(
                    "Invalid document storage path.");
        }

        try {
            Files.deleteIfExists(filePath);
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Unable to delete the document file.", exception);
        }

        documentRepository.delete(document);
    }
}
