package com.industryiq.document.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class TextChunkingService {

    private final int chunkSize;
    private final int chunkOverlap;

    public TextChunkingService(
            @Value("${industryiq.chunking.chunk-size:1000}")
            int chunkSize,

            @Value("${industryiq.chunking.chunk-overlap:200}")
            int chunkOverlap) {

        if (chunkSize <= 0) {
            throw new IllegalArgumentException(
                    "Chunk size must be greater than zero.");
        }

        if (chunkOverlap < 0 || chunkOverlap >= chunkSize) {
            throw new IllegalArgumentException(
                    "Chunk overlap must be non-negative and smaller than chunk size.");
        }

        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
    }


    public record TextChunk(
            int pageNumber,
            String content
    ) {}



    public List<TextChunk> chunkPages(
            List<PdfTextExtractionService.ExtractedPage> pages) {

        List<TextChunk> chunks = new ArrayList<>();

        if (pages == null || pages.isEmpty()) {
            return chunks;
        }

        for (PdfTextExtractionService.ExtractedPage page : pages) {

            String text = page.text();

            if (text == null || text.isBlank()) {
                continue;
            }

            int start = 0;

            while (start < text.length()) {

                int end = Math.min(
                        start + chunkSize,
                        text.length()
                );

                String chunkText = text.substring(start, end).trim();

                if (!chunkText.isEmpty()) {
                    chunks.add(new TextChunk(
                            page.pageNumber(),
                            chunkText
                    ));
                }

                if (end == text.length()) {
                    break;
                }

                start = end - chunkOverlap;
            }
        }

        return chunks;
    }
}
