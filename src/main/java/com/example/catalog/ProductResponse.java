package com.example.catalog;

import io.micronaut.serde.annotation.Serdeable;

import java.math.BigDecimal;

@Serdeable
public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        int stockAmount,
        PetType petType,
        ProductType productType) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.id(), product.sku(), product.name(), product.description(),
                product.price(), product.stockAmount(), product.petType(), product.productType());
    }
}
