package com.example.search

import com.example.catalog.*
import com.example.embedding.EmbeddingService
import com.example.location.StoreLocator
import com.example.location.StoreRecommendation
import dev.langchain4j.exception.HttpException
import io.micronaut.context.annotation.Requires
import io.micronaut.http.HttpStatus
import io.micronaut.http.exceptions.HttpStatusException
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.QueryValue
import io.micronaut.scheduling.TaskExecutors
import io.micronaut.scheduling.annotation.ExecuteOn
import io.micronaut.serde.annotation.Serdeable
import io.swagger.v3.oas.annotations.Operation
import jakarta.inject.Singleton
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.slf4j.LoggerFactory

private const val MAX_COSINE_DISTANCE = 0.65

@Serdeable
data class SearchResult(val product: ProductResponse, val closestStore: StoreRecommendation?)

@Controller("/api/search")
@ExecuteOn(TaskExecutors.BLOCKING)
@Requires(property = "petstore.database.enabled", value = "true")
class SearchController(private val search: SemanticSearchService) {
    @Get
    @Operation(summary = "Search products by meaning and recommend the closest Zurich store with stock")
    fun search(
        @QueryValue @NotBlank @Size(max = 300) q: String,
        @QueryValue latitude: Double?,
        @QueryValue longitude: Double?,
    ) = search.search(q.trim(), latitude, longitude)
}

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
class SemanticSearchService(
    private val products: ProductRepository,
    private val embeddings: EmbeddingService,
    private val stores: StoreLocator,
) {
    fun search(query: String, latitude: Double?, longitude: Double?): List<SearchResult> {
        try {
            val vector = embeddings.embed(query)
            val intent = SearchIntent.parse(query)
            val matching = attempts(intent, vector).firstOrNull { it.isNotEmpty() }.orEmpty().filter { it.stockAmount > 0 }
            return matching.map { product -> SearchResult(ProductResponse.from(product), stores.closestStockedStore(product.sku, latitude, longitude)) }
                .sortedWith(compareByDescending<SearchResult> { it.closestStore != null }.thenBy { it.closestStore?.distanceKm ?: Double.MAX_VALUE })
        } catch (error: Exception) {
            LOG.error("Semantic search failed", error)
            val root = generateSequence(error as Throwable?) { it.cause }.last()
            val detail = when (root) {
                is HttpException -> "embedding provider returned HTTP ${root.statusCode()}"
                else -> root.message?.takeIf(String::isNotBlank) ?: root.javaClass.name
            }
            throw HttpStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Semantic search failed: $detail")
        }
    }

    private fun attempts(intent: SearchIntent, vector: io.micronaut.data.model.vector.Vector): List<List<Product>> = buildList {
        if (intent.petType != null && intent.productType != null) add(products.findTop10ByPetTypeAndProductTypeAndEmbeddingNear(intent.petType, intent.productType, vector, MAX_COSINE_DISTANCE))
        if (intent.petType != null) add(products.findTop10ByPetTypeAndEmbeddingNear(intent.petType, vector, MAX_COSINE_DISTANCE))
        if (intent.productType != null) add(products.findTop10ByProductTypeAndEmbeddingNear(intent.productType, vector, MAX_COSINE_DISTANCE))
        add(products.findTop10ByEmbeddingNear(vector, MAX_COSINE_DISTANCE))
    }

    private companion object { val LOG = LoggerFactory.getLogger(SemanticSearchService::class.java) }
}

private data class SearchIntent(val petType: PetType?, val productType: ProductType?) {
    companion object {
        private val pets = mapOf("cat" to PetType.CAT, "cats" to PetType.CAT, "kitten" to PetType.CAT, "dog" to PetType.DOG, "dogs" to PetType.DOG, "puppy" to PetType.DOG, "fish" to PetType.FISH, "aquarium" to PetType.FISH, "rabbit" to PetType.RABBIT, "bunny" to PetType.RABBIT, "hamster" to PetType.HAMSTER)
        private val types = mapOf("food" to ProductType.FOOD, "treat" to ProductType.FOOD, "treats" to ProductType.FOOD, "chews" to ProductType.FOOD, "toy" to ProductType.TOY, "toys" to ProductType.TOY, "laser" to ProductType.TOY, "health" to ProductType.HEALTH, "dental" to ProductType.HEALTH, "supplement" to ProductType.HEALTH, "brush" to ProductType.GROOMING, "grooming" to ProductType.GROOMING, "tank" to ProductType.HABITAT, "habitat" to ProductType.HABITAT, "bed" to ProductType.HABITAT)
        fun parse(query: String): SearchIntent { val tokens = query.lowercase().split(Regex("[^a-z]+")); return SearchIntent(tokens.firstNotNullOfOrNull(pets::get), tokens.firstNotNullOfOrNull(types::get)) }
    }
}
