package com.industryiq.document.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfTextExtractionService {

    // Stores page number and extracted text
    public record ExtractedPage(
            int pageNumber,
            String text
    ) {}



    public List<ExtractedPage> extractPages(byte[] pdfBytes)
            throws IOException {

        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException(
                    "PDF file cannot be empty"
            );
        }

        List<ExtractedPage> extractedPages = new ArrayList<>();

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {      // 	Opens the PDF using PDFBox 3

            PDFTextStripper textStripper = new PDFTextStripper();   // 	Extracts readable text

            int totalPages = document.getNumberOfPages();

            for (int pageNumber = 1; pageNumber <= totalPages; pageNumber++) {

                textStripper.setStartPage(pageNumber);
                textStripper.setEndPage(pageNumber);

                String extractedText =
                        textStripper.getText(document).trim();

                extractedPages.add(
                        new ExtractedPage(pageNumber, extractedText)
                );
            }
        }

        return extractedPages;
    }
}

// IMP: We preserve page numbers because citations in our RAG responses must point to the correct source page.