package com.example.embedding;

import io.micronaut.serde.annotation.Serdeable;

import java.util.List;

@Serdeable
public record EmbeddingRequest(List<String> input, String model, String encodingFormat, int dimensions) {
}
