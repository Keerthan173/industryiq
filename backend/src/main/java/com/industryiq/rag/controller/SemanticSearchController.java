package com.industryiq.rag.controller;

import com.industryiq.rag.repository.SemanticSearchRepository;
import com.industryiq.rag.service.SemanticSearchService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/search")
public class SemanticSearchController {

    private final SemanticSearchService semanticSearchService;

    public SemanticSearchController(
            SemanticSearchService semanticSearchService) {
        this.semanticSearchService = semanticSearchService;
    }

    @PostMapping("/semantic")
    public SemanticSearchResponse search(
            @Valid @RequestBody SemanticSearchRequest request) {

        int topK = request.topK() == null ? 5 : request.topK();

        List<SemanticSearchRepository.SearchResult> results =
                semanticSearchService.search(
                        request.question(),
                        topK,
                        request.equipmentId(),
                        request.documentId(),
                        request.documentType()
                );

        return new SemanticSearchResponse(
                request.question(),
                results
        );
    }


    @PostMapping("/hybrid")
    public HybridSearchResponse hybridSearch(
            @Valid @RequestBody SemanticSearchRequest request) {

        int topK = request.topK() == null ? 5 : request.topK();

        List<SemanticSearchRepository.HybridSearchResult> results =
                semanticSearchService.hybridSearch(
                        request.question(),
                        topK,
                        request.equipmentId(),
                        request.documentId(),
                        request.documentType()
                );

        return new HybridSearchResponse(request.question(), results);
    }

    public record SemanticSearchRequest(
            @NotBlank(message = "Question cannot be empty")
            String question,

            @Min(value = 1, message = "topK must be at least 1")
            @Max(value = 100, message = "topK cannot exceed 100")
            Integer topK,

            UUID equipmentId,

            UUID documentId,

            String documentType
    ) {}

    public record SemanticSearchResponse(
            String question,
            List<SemanticSearchRepository.SearchResult> results
    ) {}

    public record HybridSearchResponse(
            String question,
            List<SemanticSearchRepository.HybridSearchResult> results
    ) {}
}
