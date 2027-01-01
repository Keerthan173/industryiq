package com.industryiq.rag.controller;

import com.industryiq.rag.service.EmbeddingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/embeddings")
public class EmbeddingController {

    private final EmbeddingService embeddingService;

    public EmbeddingController(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    @PostMapping("/generate")
    public EmbeddingResponse generateEmbedding(
            @RequestBody EmbeddingRequest request) {

        List<Double> embedding =
                embeddingService.generateEmbedding(request.text());

        return new EmbeddingResponse(
                embedding.size(),
                embedding
        );
    }

    public record EmbeddingRequest(String text) {}

    public record EmbeddingResponse(
            int dimensions,
            List<Double> embedding
    ) {}
}
