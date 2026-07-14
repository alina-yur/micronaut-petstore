package com.example.catalog;

import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Optional;

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
public class CatalogService {

    private final ProductRepository repository;

    public CatalogService(ProductRepository repository) {
        this.repository = repository;
    }

    public List<ProductResponse> list() {
        return repository.findAllOrderByName().stream().map(ProductResponse::from).toList();
    }

    public Optional<ProductResponse> find(long id) {
        return repository.findById(id).map(ProductResponse::from);
    }
}
