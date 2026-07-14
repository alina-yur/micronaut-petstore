package com.example.search;

import com.example.catalog.PetType;
import com.example.catalog.Product;
import com.example.catalog.ProductRepository;
import com.example.catalog.ProductType;
import com.example.embedding.EmbeddingService;
import io.micronaut.data.model.vector.Vector;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SemanticSearchServiceTest {

    @Test
    void relaxesStructuredFiltersWhenTheMostSpecificSearchIsEmpty() {
        ProductRepository repository = mock(ProductRepository.class);
        EmbeddingService embeddings = mock(EmbeddingService.class);
        Vector vector = Vector.of(new float[EmbeddingService.DIMENSIONS]);
        Product harness = product("Adventure Bed", PetType.DOG, ProductType.HABITAT, vector);
        when(embeddings.embed("durable dog toy for hiking")).thenReturn(vector);
        when(repository.findTop10ByPetTypeAndProductTypeAndEmbeddingNear(
                PetType.DOG, ProductType.TOY, vector, 0.65)).thenReturn(List.of());
        when(repository.findTop10ByPetTypeAndEmbeddingNear(PetType.DOG, vector, 0.65))
                .thenReturn(List.of(harness));

        var results = new SemanticSearchService(repository, embeddings)
                .search("durable dog toy for hiking");

        assertEquals(List.of("Adventure Bed"), results.stream().map(result -> result.name()).toList());
        verify(repository).findTop10ByPetTypeAndProductTypeAndEmbeddingNear(
                PetType.DOG, ProductType.TOY, vector, 0.65);
        verify(repository).findTop10ByPetTypeAndEmbeddingNear(PetType.DOG, vector, 0.65);
    }

    @Test
    void usesUnfilteredVectorSearchForPurelySemanticQueries() {
        ProductRepository repository = mock(ProductRepository.class);
        EmbeddingService embeddings = mock(EmbeddingService.class);
        Vector vector = Vector.of(new float[EmbeddingService.DIMENSIONS]);
        when(embeddings.embed("a cozy place to nap")).thenReturn(vector);
        when(repository.findTop10ByEmbeddingNear(vector, 0.65))
                .thenReturn(List.of(product("Cloud Bed", PetType.CAT, ProductType.HABITAT, vector)));

        var results = new SemanticSearchService(repository, embeddings).search("a cozy place to nap");

        assertEquals("Cloud Bed", results.getFirst().name());
        verify(repository).findTop10ByEmbeddingNear(vector, 0.65);
    }

    private static Product product(String name, PetType petType, ProductType type, Vector vector) {
        return new Product("SKU-1", name, "Test product", new BigDecimal("19.99"), 5,
                petType, type, vector);
    }
}
