package com.industryiq.document.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PdfTextExtractionServiceTest {

    private PdfTextExtractionService extractionService;

    @BeforeEach
    void setUp() {
        extractionService = new PdfTextExtractionService();
    }

    @Test
    void shouldExtractTextFromSinglePagePdf() throws IOException {

        byte[] pdfBytes = createPdf(
                "Industrial Pump Maintenance Manual"
        );

        List<PdfTextExtractionService.ExtractedPage> pages =
                extractionService.extractPages(pdfBytes);

        assertEquals(1, pages.size());
        assertEquals(1, pages.get(0).pageNumber());
        assertTrue(pages.get(0).text()
                .contains("Industrial Pump Maintenance Manual"));
    }

    @Test
    void shouldExtractTextFromMultiplePagesPdf() throws IOException {

        byte[] pdfBytes = createPdf(
                "Page one pump inspection",
                "Page two bearing maintenance"
        );

        List<PdfTextExtractionService.ExtractedPage> pages =
                extractionService.extractPages(pdfBytes);

        assertEquals(2, pages.size());

        assertEquals(1, pages.get(0).pageNumber());
        assertTrue(pages.get(0).text()
                .contains("Page one pump inspection"));

        assertEquals(2, pages.get(1).pageNumber());
        assertTrue(pages.get(1).text()
                .contains("Page two bearing maintenance"));
    }

    @Test
    void shouldReturnEmptyTextForBlankPdfPage() throws IOException {

        byte[] pdfBytes = createBlankPdf();

        List<PdfTextExtractionService.ExtractedPage> pages =
                extractionService.extractPages(pdfBytes);

        assertEquals(1, pages.size());
        assertEquals(1, pages.get(0).pageNumber());
        assertTrue(pages.get(0).text().isEmpty());
    }

    @Test
    void shouldRejectEmptyPdfBytes() {

        assertThrows(
                IllegalArgumentException.class,
                () -> extractionService.extractPages(new byte[0])
        );
    }

    @Test
    void shouldRejectNullPdfBytes() {

        assertThrows(
                IllegalArgumentException.class,
                () -> extractionService.extractPages(null)
        );
    }

    private byte[] createPdf(String... pageTexts) throws IOException {

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            for (String pageText : pageTexts) {

                PDPage page = new PDPage();
                document.addPage(page);

                try (PDPageContentStream content =
                             new PDPageContentStream(document, page)) {

                    content.beginText();
                    content.setFont(
                            new PDType1Font(
                                    Standard14Fonts.FontName.HELVETICA
                            ),
                            12
                    );
                    content.newLineAtOffset(50, 750);
                    content.showText(pageText);
                    content.endText();
                }
            }

            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] createBlankPdf() throws IOException {

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            document.addPage(new PDPage());
            document.save(output);

            return output.toByteArray();
        }
    }
}
