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
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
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
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final EquipmentRepository equipmentRepository;
    private final Path storageLocation;

    public DocumentService(
            DocumentRepository documentRepository,
            EquipmentRepository equipmentRepository,
            @Value("${industryiq.storage.documents-location}") String storageLocation) {

        this.documentRepository = documentRepository;
        this.equipmentRepository = equipmentRepository;
        this.storageLocation = Path.of(storageLocation).toAbsolutePath().normalize();
    }

    @Transactional
    public DocumentResponse uploadDocument(
            MultipartFile file,     // 	Receives the uploaded PDF from an HTTP request
            DocumentUploadRequest request) {

        // 1. Validate the uploaded file.
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please upload a non-empty PDF file.");
        }

        // 2. Read file bytes.
        byte[] fileBytes;

        try {
            fileBytes = file.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to read the uploaded file.", exception);
        }

        // 3. Validate that the file is a readable PDF.
        try (PDDocument ignored = Loader.loadPDF(fileBytes)) {
            // Successfully parsed as a PDF.
        } catch (IOException exception) {
            throw new IllegalArgumentException("The uploaded file is not a valid PDF.");
        }

        // 4. Calculate SHA-256 checksum.
        String sha256 = calculateSha256(fileBytes);

        // 5. Prevent duplicate documents.
        if (documentRepository.existsBySha256(sha256)) {
            throw new DuplicateDocumentException(
                    "This document has already been uploaded.");
        }

        // 6. Find the linked equipment, if supplied.
        Equipment equipment = null;

        if (request.equipmentId() != null) {
            equipment = equipmentRepository.findById(request.equipmentId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Equipment not found with ID: " + request.equipmentId()));
        }

        // 7. Generate a safe server-side filename.
        String storageKey = UUID.randomUUID() + ".pdf";
        Path destination = storageLocation.resolve(storageKey).normalize();

        if (!destination.startsWith(storageLocation)) {
            throw new IllegalArgumentException("Invalid document storage path.");
        }

        // 8. Save the PDF outside the database.
        try {
            Files.createDirectories(storageLocation);
            Files.write(destination, fileBytes);
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to save the uploaded PDF.", exception);
        }

        try {
            // 9. Create the document metadata.
            Document document = new Document();
            document.setEquipment(equipment);
            document.setTitle(request.title().trim());
            document.setDocumentType(request.documentType().trim());
            document.setManufacturer(request.manufacturer());
            document.setEquipmentModel(request.equipmentModel());
            document.setStorageKey(storageKey);
            document.setSha256(sha256);
            document.setProcessingStatus(DocumentProcessingStatus.UPLOADED);
            document.setRetryCount(0);

            // 10. Save metadata in PostgreSQL.
            Document savedDocument = documentRepository.save(document);

            return mapToResponse(savedDocument);

        } catch (RuntimeException exception) {
            // Remove the file if saving its metadata fails.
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
            byte[] hash = digest.digest(fileBytes);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable.", exception);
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

        // 1. Find the document or throw 404.
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document not found with ID: " + id));

        // 2. Resolve the physical PDF path safely.
        Path filePath = storageLocation.resolve(document.getStorageKey())
                .normalize();

        if (!filePath.startsWith(storageLocation)) {
            throw new IllegalStateException("Invalid document storage path.");
        }

        // 3. Delete the physical PDF.
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Unable to delete the document file.", exception);
        }

        // 4. Delete the database record.
        documentRepository.delete(document);
    }

}
