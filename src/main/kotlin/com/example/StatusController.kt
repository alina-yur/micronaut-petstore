package com.example

import com.example.embedding.EmbeddingService
import io.micronaut.context.annotation.Value
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.serde.annotation.Serdeable

@Controller("/api/status")
class StatusController(
    @Value("\${petstore.database.enabled:false}") private val databaseEnabled: Boolean,
    private val embeddings: EmbeddingService,
) {
    @Get
    fun status() = Status(databaseEnabled, embeddings.isConfigured(), databaseEnabled && embeddings.isConfigured())
}

@Serdeable
data class Status(val databaseEnabled: Boolean, val embeddingsConfigured: Boolean, val searchReady: Boolean)
