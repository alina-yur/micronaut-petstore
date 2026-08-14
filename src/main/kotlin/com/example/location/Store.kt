package com.example.location

import io.micronaut.context.annotation.Requires
import io.micronaut.core.annotation.Nullable
import io.micronaut.data.annotation.GeneratedValue
import io.micronaut.data.annotation.Id
import io.micronaut.data.annotation.MappedEntity
import io.micronaut.data.annotation.Query
import io.micronaut.data.jdbc.annotation.JdbcRepository
import io.micronaut.data.model.query.builder.sql.Dialect
import io.micronaut.data.repository.CrudRepository
import io.micronaut.serde.annotation.Serdeable
import jakarta.inject.Singleton
import kotlin.math.*

@MappedEntity("stores")
data class Store(
    @field:Id @field:GeneratedValue(GeneratedValue.Type.IDENTITY) @field:Nullable val id: Long? = null,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
)

@MappedEntity("store_inventory")
data class StoreInventory(
    @field:Id @field:GeneratedValue(GeneratedValue.Type.IDENTITY) @field:Nullable val id: Long? = null,
    val storeId: Long,
    val productId: Long,
    val stockAmount: Int,
)

@Requires(property = "petstore.database.enabled", value = "true")
@JdbcRepository(dialect = Dialect.ORACLE)
interface StoreRepository : CrudRepository<Store, Long> {
    @Query("SELECT s.* FROM stores s JOIN store_inventory i ON i.store_id = s.id JOIN products p ON p.id = i.product_id WHERE p.sku = :sku AND i.stock_amount > 0")
    fun findStockedBySku(sku: String): List<Store>
}

@Requires(property = "petstore.database.enabled", value = "true")
@JdbcRepository(dialect = Dialect.ORACLE)
interface StoreInventoryRepository : CrudRepository<StoreInventory, Long> {
    fun existsByStoreIdAndProductId(storeId: Long, productId: Long): Boolean
}

@Serdeable
data class StoreRecommendation(val name: String, val address: String, val distanceKm: Double)

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
class StoreLocator(private val stores: StoreRepository) {
    fun closestStockedStore(sku: String, latitude: Double?, longitude: Double?): StoreRecommendation? {
        val origin = GeoPoint(latitude ?: ZURICH_LATITUDE, longitude ?: ZURICH_LONGITUDE)
        return stores.findStockedBySku(sku)
            .map { store -> StoreRecommendation(store.name, store.address, distanceKm(origin, GeoPoint(store.latitude, store.longitude))) }
            .minByOrNull(StoreRecommendation::distanceKm)
    }

    private fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLon / 2).pow(2)
        return (6371.0088 * 2 * atan2(sqrt(h), sqrt(1 - h)) * 10).roundToInt() / 10.0
    }

    private data class GeoPoint(val latitude: Double, val longitude: Double)
    companion object { const val ZURICH_LATITUDE = 47.3769; const val ZURICH_LONGITUDE = 8.5417 }
}
