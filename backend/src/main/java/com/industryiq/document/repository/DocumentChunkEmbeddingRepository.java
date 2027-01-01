package com.industryiq.document.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class DocumentChunkEmbeddingRepository {

    private final JdbcTemplate jdbcTemplate;

    public DocumentChunkEmbeddingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void updateEmbedding(
            UUID chunkId,
            List<Double> embedding,
            String modelName) {

        // It verifies that the vector has 768 values.
        if (embedding == null || embedding.size() != 768) {
            throw new IllegalArgumentException(
                    "Embedding must contain exactly 768 dimensions."
            );
        }

        // Converts the Java list into PostgreSQL vector format.
        String vectorValue = embedding.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));

        String sql = """
                UPDATE document_chunks
                SET embedding = ?::vector,
                    embedding_model = ?
                WHERE id = ?
                """;

        int updatedRows = jdbcTemplate.update(
                sql,
                vectorValue,
                modelName,
                chunkId
        );

        if (updatedRows != 1) {
            throw new IllegalStateException(
                    "Could not update embedding for chunk: " + chunkId
            );
        }
    }
}
