package com.industryiq.document.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextChunkingServiceTest {

    private TextChunkingService chunkingService;

    @BeforeEach
    void setUp() {
        chunkingService = new TextChunkingService(1000, 200);
    }

    @Test
    void shouldCreateSingleChunkForShortText() {

        var pages = List.of(
                new PdfTextExtractionService.ExtractedPage(
                        1, "Industrial pump maintenance instructions"
                )
        );

        var chunks = chunkingService.chunkPages(pages);

        assertEquals(1, chunks.size());
        assertEquals(1, chunks.get(0).pageNumber());
        assertEquals(
                "Industrial pump maintenance instructions",
                chunks.get(0).content()
        );
    }

    @Test
    void shouldCreateMultipleChunksForLongText() {

        String text = "A".repeat(2500);

        var pages = List.of(
                new PdfTextExtractionService.ExtractedPage(1, text)
        );

        var chunks = chunkingService.chunkPages(pages);

        assertEquals(3, chunks.size());

        assertEquals(1000, chunks.get(0).content().length());
        assertEquals(1000, chunks.get(1).content().length());
        assertEquals(900, chunks.get(2).content().length());
    }

    @Test
    void shouldPreserveOverlapBetweenChunks() {

        String text = "A".repeat(2500);

        var pages = List.of(
                new PdfTextExtractionService.ExtractedPage(1, text)
        );

        var chunks = chunkingService.chunkPages(pages);

        assertEquals(
                chunks.get(0).content().substring(800),
                chunks.get(1).content().substring(0, 200)
        );

        assertEquals(
                chunks.get(1).content().substring(800),
                chunks.get(2).content().substring(0, 200)
        );
    }

    @Test
    void shouldPreserveOriginalPageNumbers() {

        var pages = List.of(
                new PdfTextExtractionService.ExtractedPage(
                        3, "A".repeat(1500)
                ),
                new PdfTextExtractionService.ExtractedPage(
                        7, "B".repeat(500)
                )
        );

        var chunks = chunkingService.chunkPages(pages);

        assertEquals(3, chunks.get(0).pageNumber());
        assertEquals(3, chunks.get(1).pageNumber());
        assertEquals(7, chunks.get(2).pageNumber());
    }

    @Test
    void shouldSkipBlankPages() {

        var pages = List.of(
                new PdfTextExtractionService.ExtractedPage(1, ""),
                new PdfTextExtractionService.ExtractedPage(2, "   "),
                new PdfTextExtractionService.ExtractedPage(
                        3, "Pump maintenance information"
                )
        );

        var chunks = chunkingService.chunkPages(pages);

        assertEquals(1, chunks.size());
        assertEquals(3, chunks.get(0).pageNumber());
    }

    @Test
    void shouldReturnEmptyListForNoPages() {

        var chunks = chunkingService.chunkPages(List.of());

        assertTrue(chunks.isEmpty());
    }

    @Test
    void shouldRejectInvalidChunkSize() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TextChunkingService(0, 0)
        );
    }

    @Test
    void shouldRejectInvalidOverlap() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TextChunkingService(1000, 1000)
        );
    }

    @Test
    void shouldHandleNullPages() {

        var chunks = chunkingService.chunkPages(null);

        assertTrue(chunks.isEmpty());
    }
}
