package com.example.embedding

import dev.langchain4j.model.embedding.EmbeddingModel
import io.micronaut.context.annotation.Value
import io.micronaut.data.model.vector.Vector
import io.micronaut.http.HttpStatus
import io.micronaut.http.exceptions.HttpStatusException
import jakarta.inject.Singleton

@Singleton
class EmbeddingService(
    private val model: EmbeddingModel,
    @Value("\${langchain4j.open-ai.api-key:}") private val apiKey: String,
) {
    fun isConfigured() = apiKey.isNotBlank()

    /** LangChain4j owns provider serialization and response handling; the database keeps its native vector type. */
    fun embed(text: String): Vector {
        if (!isConfigured()) throw HttpStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Semantic search requires OPENAI_API_KEY")
        val values = model.embed(text).content().vector()
        if (values.size != DIMENSIONS) throw HttpStatusException(HttpStatus.BAD_GATEWAY, "The embedding provider returned an unexpected vector dimension")
        return Vector.of(*values)
    }

    companion object { const val DIMENSIONS = 1536 }
}
