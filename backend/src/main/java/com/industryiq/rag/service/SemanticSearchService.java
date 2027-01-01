package com.industryiq.rag.service;

import com.industryiq.rag.repository.SemanticSearchRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class SemanticSearchService {

    private final EmbeddingService embeddingService;
    private final SemanticSearchRepository semanticSearchRepository;

    public SemanticSearchService(
            EmbeddingService embeddingService,
            SemanticSearchRepository semanticSearchRepository) {

        this.embeddingService = embeddingService;
        this.semanticSearchRepository = semanticSearchRepository;
    }

    public List<SemanticSearchRepository.SearchResult> search(
            String question,
            int topK,
            UUID equipmentId,
            UUID documentId,
            String documentType) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Search question cannot be empty."
            );
        }

        // Convert the question into a vector.
        List<Double> queryEmbedding =
                embeddingService.generateEmbedding(question);

        // Search using the optional metadata filters.
        return semanticSearchRepository.search(
                queryEmbedding,
                topK,
                equipmentId,
                documentId,
                documentType
        );
    }



    public List<SemanticSearchRepository.HybridSearchResult> hybridSearch(
            String question,
            int topK,
            UUID equipmentId,
            UUID documentId,
            String documentType) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Search question cannot be empty.");
        }

        List<Double> queryEmbedding =
                embeddingService.generateEmbedding(question);

        return semanticSearchRepository.hybridSearch(
                queryEmbedding,
                question,
                topK,
                equipmentId,
                documentId,
                documentType
        );
    }
}
