package com.example;

import com.example.embedding.EmbeddingService;
import io.micronaut.context.annotation.Value;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.serde.annotation.Serdeable;

@Controller("/api/status")
public class StatusController {

    private final boolean databaseEnabled;
    private final EmbeddingService embeddingService;

    public StatusController(@Value("${petstore.database.enabled:false}") boolean databaseEnabled,
                            EmbeddingService embeddingService) {
        this.databaseEnabled = databaseEnabled;
        this.embeddingService = embeddingService;
    }

    @Get
    public Status status() {
        return new Status(databaseEnabled, embeddingService.isConfigured(),
                databaseEnabled && embeddingService.isConfigured());
    }

    @Serdeable
    public record Status(boolean databaseEnabled, boolean embeddingsConfigured, boolean searchReady) {
    }
}
