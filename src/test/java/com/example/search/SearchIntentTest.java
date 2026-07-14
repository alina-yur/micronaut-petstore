package com.example.search;

import com.example.catalog.PetType;
import com.example.catalog.ProductType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SearchIntentTest {

    @Test
    void extractsPetAndProductFiltersFromNaturalLanguage() {
        SearchIntent intent = SearchIntent.parse("Healthy dental treats for my puppy");

        assertEquals(PetType.DOG, intent.petType());
        assertEquals(ProductType.HEALTH, intent.productType());
    }

    @Test
    void leavesSemanticOnlyQueriesUnfiltered() {
        SearchIntent intent = SearchIntent.parse("something calming for stormy evenings");

        assertNull(intent.petType());
        assertNull(intent.productType());
    }
}
