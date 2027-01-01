package com.industryiq.rag.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class SemanticSearchRepository {

    private final JdbcTemplate jdbcTemplate;

    public SemanticSearchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SearchResult> search(
            List<Double> queryEmbedding,
            int topK,
            UUID equipmentId,
            UUID documentId,
            String documentType) {

        if (queryEmbedding == null || queryEmbedding.size() != 768) {
            throw new IllegalArgumentException(
                    "Query embedding must contain 768 dimensions."
            );
        }

        if (topK <= 0 || topK > 100) {
            throw new IllegalArgumentException(
                    "topK must be between 1 and 100."
            );
        }

        String vectorValue = queryEmbedding.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));

        String sql = """
                SELECT
                    c.id AS chunk_id,
                    c.document_id,
                    c.revision_id,
                    c.equipment_id,
                    c.page_start,
                    c.page_end,
                    c.chunk_index,
                    c.content,
                    d.title AS document_title,
                    d.document_type,
                    1 - (c.embedding <=> ?::vector) AS similarity_score
                FROM document_chunks c
                JOIN documents d
                    ON d.id = c.document_id
                JOIN document_revisions r
                    ON r.id = c.revision_id
                WHERE c.embedding IS NOT NULL
                  AND r.revision_status = 'CURRENT'
                  AND (?::uuid IS NULL OR c.equipment_id = ?::uuid)
                  AND (?::uuid IS NULL OR c.document_id = ?::uuid)
                  AND (?::varchar IS NULL OR d.document_type = ?::varchar)
                ORDER BY c.embedding <=> ?::vector
                LIMIT ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SearchResult(
                        rs.getObject("chunk_id", UUID.class),
                        rs.getObject("document_id", UUID.class),
                        rs.getObject("revision_id", UUID.class),
                        rs.getObject("equipment_id", UUID.class),
                        rs.getString("document_title"),
                        rs.getString("document_type"),
                        rs.getInt("page_start"),
                        rs.getInt("page_end"),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getDouble("similarity_score")
                ),
                vectorValue,
                equipmentId,
                equipmentId,
                documentId,
                documentId,
                documentType,
                documentType,
                vectorValue,
                topK
        );
    }

    public record SearchResult(
            UUID chunkId,
            UUID documentId,
            UUID revisionId,
            UUID equipmentId,
            String documentTitle,
            String documentType,
            int pageStart,
            int pageEnd,
            int chunkIndex,
            String content,
            double similarityScore
    ) {}
}



/*
Important SQL
1 - (c.embedding <=> ?::vector)

- <=> calculates cosine distance.
- Subtracting distance from 1 gives cosine similarity.
- A higher similarity score means the vectors are closer in direction.
For example, a score of 0.90 indicates a stronger vector similarity than 0.50.
It is not a guarantee that the retrieved text is factually correct.
 */