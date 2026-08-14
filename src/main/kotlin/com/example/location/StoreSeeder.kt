package com.example.location

import com.example.catalog.ProductRepository
import io.micronaut.context.annotation.Requires
import io.micronaut.context.event.StartupEvent
import io.micronaut.core.annotation.Order
import io.micronaut.runtime.event.annotation.EventListener
import jakarta.inject.Singleton

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
@Requires(property = "petstore.seed.enabled", value = "true")
class StoreSeeder(
    private val stores: StoreRepository,
    private val inventory: StoreInventoryRepository,
    private val products: ProductRepository,
) {
    @EventListener
    @Order(100)
    fun seed(@Suppress("UNUSED_PARAMETER") event: StartupEvent) {
        val seeded = if (stores.count() == 0L) {
            stores.saveAll(listOf(
                Store(name = "Vector Pets Niederdorf", address = "Niederdorfstrasse 24, 8001 Zürich", latitude = 47.3734, longitude = 8.5433),
                Store(name = "Vector Pets Enge", address = "Stockerstrasse 47, 8002 Zürich", latitude = 47.3651, longitude = 8.5306),
                Store(name = "Vector Pets Oerlikon", address = "Hofwiesenstrasse 370, 8050 Zürich", latitude = 47.4097, longitude = 8.5441),
            )).toList()
        } else {
            stores.findAll().toList()
        }
        products.findAllOrderByName().forEachIndexed { index, product ->
            // Intentionally uneven: semantic relevance alone must not imply local availability.
            seeded.filterIndexed { storeIndex, _ -> (index + storeIndex) % 3 != 0 }
                .forEach { store ->
                    val storeId = requireNotNull(store.id)
                    val productId = requireNotNull(product.id)
                    if (!inventory.existsByStoreIdAndProductId(storeId, productId)) {
                        inventory.save(StoreInventory(storeId = storeId, productId = productId, stockAmount = 2 + (index % 7)))
                    }
                }
        }
    }
}
