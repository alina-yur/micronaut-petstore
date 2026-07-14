package com.example.catalog;

import io.micronaut.context.annotation.Requires;
import io.micronaut.data.annotation.Repository;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.model.vector.Vector;
import io.micronaut.data.repository.CrudRepository;

import java.util.List;

@Requires(property = "petstore.database.enabled", value = "true")
@JdbcRepository(dialect = Dialect.ORACLE)
@Repository
public interface ProductRepository extends CrudRepository<Product, Long> {

    List<Product> findAllOrderByName();

    List<Product> findTop10ByEmbeddingNear(Vector embedding, Double maxDistance);

    List<Product> findTop10ByPetTypeAndEmbeddingNear(PetType petType, Vector embedding, Double maxDistance);

    List<Product> findTop10ByProductTypeAndEmbeddingNear(ProductType productType, Vector embedding, Double maxDistance);

    List<Product> findTop10ByPetTypeAndProductTypeAndEmbeddingNear(
            PetType petType, ProductType productType, Vector embedding, Double maxDistance);
}
