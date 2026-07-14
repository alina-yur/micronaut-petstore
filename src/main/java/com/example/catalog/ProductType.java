package com.example.catalog;

import io.micronaut.serde.annotation.Serdeable;

@Serdeable
public enum ProductType {
    FOOD,
    TOY,
    HEALTH,
    GROOMING,
    HABITAT
}
