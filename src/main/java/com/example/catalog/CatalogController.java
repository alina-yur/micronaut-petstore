package com.example.catalog;

import io.micronaut.context.annotation.Requires;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Controller("/api/products")
@Requires(property = "petstore.database.enabled", value = "true")
@Tag(name = "Catalog")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @Get
    @Operation(summary = "List the pet-store catalog")
    public List<ProductResponse> list() {
        return catalogService.list();
    }

    @Get("/{id}")
    @Operation(summary = "Get one catalog product")
    public HttpResponse<ProductResponse> get(long id) {
        return catalogService.find(id).map(HttpResponse::ok).orElseGet(HttpResponse::notFound);
    }
}
