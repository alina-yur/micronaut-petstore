package com.example.embedding;

import io.micronaut.serde.annotation.Serdeable;

import java.util.List;

@Serdeable
public record EmbeddingResponse(List<EmbeddingData> data, String model, Usage usage) {

    @Serdeable
    public record EmbeddingData(List<Float> embedding, int index) {
    }

    @Serdeable
    public record Usage(int promptTokens, int totalTokens) {
    }
}
