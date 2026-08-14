package com.example.catalog

import com.example.embedding.EmbeddingService
import io.micronaut.context.annotation.Requires
import io.micronaut.context.event.StartupEvent
import io.micronaut.core.annotation.Order
import io.micronaut.core.annotation.Nullable
import io.micronaut.data.annotation.DateCreated
import io.micronaut.data.annotation.DateUpdated
import io.micronaut.data.annotation.GeneratedValue
import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import io.micronaut.data.annotation.Query
import io.micronaut.data.annotation.VectorIndex
import io.micronaut.data.annotation.VectorIndexType
import io.micronaut.data.annotation.VectorStorage
import io.micronaut.data.jdbc.annotation.JdbcRepository
import io.micronaut.data.model.query.builder.sql.Dialect
import io.micronaut.data.model.vector.Vector
import io.micronaut.data.repository.CrudRepository
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.runtime.event.annotation.EventListener
import io.micronaut.serde.annotation.Serdeable
import io.swagger.v3.oas.annotations.Operation
import jakarta.inject.Singleton
import java.math.BigDecimal
import java.time.Instant

enum class PetType { DOG, CAT, FISH, RABBIT, HAMSTER }
enum class ProductType { FOOD, TOY, HEALTH, GROOMING, HABITAT }

@MappedEntity("products")
data class Product(
    @field:Id @field:GeneratedValue(GeneratedValue.Type.IDENTITY) @field:Nullable val id: Long? = null,
    val sku: String,
    val name: String,
    val description: String,
    val price: BigDecimal,
    val stockAmount: Int,
    val petType: PetType,
    val productType: ProductType,
    @field:VectorStorage(length = 1536)
    @field:VectorIndex(vectorIndexType = VectorIndexType.HNSW, distanceType = VectorIndexType.DistanceType.COSINE, accuracy = 90)
    val embedding: Vector,
    @field:DateCreated @field:Nullable val createdAt: Instant? = null,
    @field:DateUpdated @field:Nullable val updatedAt: Instant? = null,
)

@Requires(property = "petstore.database.enabled", value = "true")
@JdbcRepository(dialect = Dialect.ORACLE)
interface ProductRepository : CrudRepository<Product, Long> {
    fun findAllOrderByName(): List<Product>
    fun findBySku(sku: String): Product?
    @Query("SELECT * FROM products WHERE sku = :sku FOR UPDATE") fun findBySkuForUpdate(sku: String): Product?
    @Query("UPDATE products SET stock_amount = :stockAmount, updated_at = SYSTIMESTAMP WHERE id = :id") fun updateStockAmount(id: Long, stockAmount: Int): Long
    fun findTop10ByEmbeddingNear(embedding: Vector, maxDistance: Double): List<Product>
    fun findTop10ByPetTypeAndEmbeddingNear(petType: PetType, embedding: Vector, maxDistance: Double): List<Product>
    fun findTop10ByProductTypeAndEmbeddingNear(productType: ProductType, embedding: Vector, maxDistance: Double): List<Product>
    fun findTop10ByPetTypeAndProductTypeAndEmbeddingNear(petType: PetType, productType: ProductType, embedding: Vector, maxDistance: Double): List<Product>
}

@Serdeable
data class ProductResponse(
    val id: Long?, val sku: String, val name: String, val description: String, val price: BigDecimal,
    val stockAmount: Int, val petType: PetType, val productType: ProductType,
) {
    companion object { fun from(product: Product) = ProductResponse(product.id, product.sku, product.name, product.description, product.price, product.stockAmount, product.petType, product.productType) }
}

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
class CatalogService(private val repository: ProductRepository) {
    fun list() = repository.findAllOrderByName().map(ProductResponse::from)
    fun find(id: Long) = repository.findById(id).map(ProductResponse::from)
}

@Controller("/api/products")
@Requires(property = "petstore.database.enabled", value = "true")
class CatalogController(private val catalog: CatalogService) {
    @Get @Operation(summary = "List the pet-store catalog") fun list() = catalog.list()
    @Get("/{id}") @Operation(summary = "Get one catalog product") fun get(id: Long): HttpResponse<ProductResponse> = catalog.find(id).map { HttpResponse.ok(it) }.orElseGet { HttpResponse.notFound() }
}

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
@Requires(property = "petstore.seed.enabled", value = "true")
class CatalogSeeder(private val products: ProductRepository, private val embeddings: EmbeddingService) {
    @EventListener
    @Order(0)
    fun seed(@Suppress("UNUSED_PARAMETER") event: StartupEvent) {
        if (products.count() != 0L) return
        val seeds = catalog()
        products.saveAll(seeds.map { seed -> seed.toProduct(embeddings.embed(seed.embeddingText())) })
    }

    private data class Seed(val sku: String, val name: String, val description: String, val price: String, val stock: Int, val pet: PetType, val type: ProductType) {
        fun embeddingText() = "$name. $description. For ${pet.name.lowercase()}. Category ${type.name.lowercase()}."
        fun toProduct(embedding: Vector) = Product(sku = sku, name = name, description = description, price = BigDecimal(price), stockAmount = stock, petType = pet, productType = type, embedding = embedding)
    }

    private fun catalog() = listOf(
        Seed("DOG-HEALTH-001", "Labrador Bark Control Chews", "Calming daily chews for excitable medium and large dogs.", "15.00", 22, PetType.DOG, ProductType.HEALTH),
        Seed("DOG-TOY-001", "Heavy Duty Rope for Large Breeds", "A durable cotton rope for tugging, fetching, and energetic play.", "12.00", 31, PetType.DOG, ProductType.TOY),
        Seed("DOG-FOOD-001", "Grain-Free Beef Dog Food", "High-protein beef recipe for active adult dogs.", "24.00", 18, PetType.DOG, ProductType.FOOD),
        Seed("DOG-FOOD-002", "Peanut Butter Training Treats", "Small soft rewards suited to puppy and adult dog training.", "9.00", 45, PetType.DOG, ProductType.FOOD),
        Seed("DOG-HEALTH-002", "Dental Sticks for Small Dogs", "Daily dental chews sized for small mouths.", "13.00", 28, PetType.DOG, ProductType.HEALTH),
        Seed("DOG-GROOM-001", "Double-Coat Deshedding Brush", "A gentle grooming tool for thick and double-coated dogs.", "16.00", 14, PetType.DOG, ProductType.GROOMING),
        Seed("DOG-HOME-001", "Cooling Travel Mat", "A foldable cooling bed for warm days and summer travel.", "28.00", 12, PetType.DOG, ProductType.HABITAT),
        Seed("CAT-TOY-001", "Silent Laser Pointer for Kittens", "A quiet rechargeable laser toy for curious indoor cats.", "8.00", 37, PetType.CAT, ProductType.TOY),
        Seed("CAT-GROOM-001", "Long-Hair Cat Brush", "A soft slicker brush that detangles long cat coats.", "11.00", 19, PetType.CAT, ProductType.GROOMING),
        Seed("CAT-FOOD-001", "Gourmet Tuna Souffle", "A tender tuna wet-food recipe for discerning adult cats.", "18.00", 24, PetType.CAT, ProductType.FOOD),
        Seed("CAT-FOOD-002", "Chicken Soup for Senior Cats", "Hydrating chicken recipe with a soft texture for older cats.", "12.00", 16, PetType.CAT, ProductType.FOOD),
        Seed("CAT-TOY-002", "Catnip Mouse Toy", "A refillable catnip mouse for stalking and pouncing games.", "7.00", 42, PetType.CAT, ProductType.TOY),
        Seed("CAT-HEALTH-001", "Urinary Support Chews", "Chicken-flavored urinary tract support for adult cats.", "14.00", 20, PetType.CAT, ProductType.HEALTH),
        Seed("CAT-HOME-001", "Indoor Window Perch", "A padded suction-mounted window bed for indoor cats.", "32.00", 9, PetType.CAT, ProductType.HABITAT),
        Seed("FISH-HOME-001", "Starter Aquarium", "A compact glass tank for small freshwater fish.", "48.00", 8, PetType.FISH, ProductType.HABITAT),
        Seed("FISH-FOOD-001", "Tropical Community Flakes", "Balanced floating flakes for tropical community fish.", "6.00", 50, PetType.FISH, ProductType.FOOD),
        Seed("FISH-HEALTH-001", "Freshwater Conditioner", "Tap-water conditioner that protects freshwater fish.", "11.00", 26, PetType.FISH, ProductType.HEALTH),
        Seed("FISH-HOME-002", "Quiet Bubble Filter", "A low-noise filter for small and medium fish tanks.", "22.00", 17, PetType.FISH, ProductType.HABITAT),
        Seed("RABBIT-FOOD-001", "Timothy Hay Bites", "High-fiber hay treats for rabbits and bunnies.", "8.00", 34, PetType.RABBIT, ProductType.FOOD),
        Seed("RABBIT-HOME-001", "Woven Grass Hideaway", "An edible woven shelter for resting rabbits.", "25.00", 11, PetType.RABBIT, ProductType.HABITAT),
        Seed("HAMSTER-TOY-001", "Silent Exercise Wheel", "A stable quiet wheel for nighttime hamster exercise.", "19.00", 15, PetType.HAMSTER, ProductType.TOY),
        Seed("HAMSTER-HOME-001", "Paper Nesting Habitat", "Dust-free paper bedding for burrowing hamsters.", "10.00", 40, PetType.HAMSTER, ProductType.HABITAT),
    )
}
