package com.industryiq.rag.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmbeddingService {

    private static final int EXPECTED_DIMENSIONS = 768;

    private final EmbeddingModel embeddingModel;    // Spring AI interface that communicates with Nomic through Ollama.

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public List<Double> generateEmbedding(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be empty when generating embeddings."
            );
        }

        float[] embedding = embeddingModel.embed(text); // sends text to the embedding model

        // Dimension validation
        if (embedding.length != EXPECTED_DIMENSIONS) {
            throw new IllegalStateException(
                    "Unexpected embedding dimensions. Expected "
                            + EXPECTED_DIMENSIONS
                            + " but received "
                            + embedding.length
            );
        }

        List<Double> result = new java.util.ArrayList<>(embedding.length);
        // List<Double>: gives us a convenient Java representation for the vector.

        for (float value : embedding) {
            result.add((double) value);
        }

        return result;
    }
}
