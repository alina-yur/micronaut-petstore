package com.example.search;

import com.example.catalog.Product;
import com.example.catalog.ProductRepository;
import com.example.catalog.ProductResponse;
import com.example.embedding.EmbeddingService;
import io.micronaut.context.annotation.Requires;
import io.micronaut.data.model.vector.Vector;
import jakarta.inject.Singleton;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
public class SemanticSearchService {

    private static final double MAX_COSINE_DISTANCE = 0.65;

    private final ProductRepository repository;
    private final EmbeddingService embeddingService;

    public SemanticSearchService(ProductRepository repository, EmbeddingService embeddingService) {
        this.repository = repository;
        this.embeddingService = embeddingService;
    }

    public List<ProductResponse> search(String query) {
        Vector vector = embeddingService.embed(query);
        SearchIntent intent = SearchIntent.parse(query);

        Set<Supplier<List<Product>>> attempts = new LinkedHashSet<>();
        if (intent.petType() != null && intent.productType() != null) {
            attempts.add(() -> repository.findTop10ByPetTypeAndProductTypeAndEmbeddingNear(
                    intent.petType(), intent.productType(), vector, MAX_COSINE_DISTANCE));
        }
        if (intent.petType() != null) {
            attempts.add(() -> repository.findTop10ByPetTypeAndEmbeddingNear(
                    intent.petType(), vector, MAX_COSINE_DISTANCE));
        }
        if (intent.productType() != null) {
            attempts.add(() -> repository.findTop10ByProductTypeAndEmbeddingNear(
                    intent.productType(), vector, MAX_COSINE_DISTANCE));
        }
        attempts.add(() -> repository.findTop10ByEmbeddingNear(vector, MAX_COSINE_DISTANCE));

        return attempts.stream()
                .map(Supplier::get)
                .filter(products -> !products.isEmpty())
                .findFirst()
                .orElseGet(List::of)
                .stream()
                .map(ProductResponse::from)
                .toList();
    }
}
