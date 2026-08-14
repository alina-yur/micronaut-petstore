package com.example.catalog;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.DateUpdated;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;
import io.micronaut.data.annotation.VectorIndex;
import io.micronaut.data.annotation.VectorIndexType;
import io.micronaut.data.annotation.VectorStorage;
import io.micronaut.data.model.vector.Vector;

import java.math.BigDecimal;
import java.time.Instant;

@MappedEntity("products")
public record Product(
        @Id @GeneratedValue(GeneratedValue.Type.IDENTITY) @Nullable Long id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        int stockAmount,
        PetType petType,
        ProductType productType,
        @VectorStorage(length = 1536)
        @VectorIndex(
                vectorIndexType = VectorIndexType.HNSW,
                distanceType = VectorIndexType.DistanceType.COSINE,
                accuracy = 90)
        Vector embedding,
        @DateCreated @Nullable Instant createdAt,
        @DateUpdated @Nullable Instant updatedAt) {

    public Product(String sku, String name, String description, BigDecimal price, int stockAmount,
                   PetType petType, ProductType productType, Vector embedding) {
        this(null, sku, name, description, price, stockAmount, petType, productType, embedding, null, null);
    }
}
