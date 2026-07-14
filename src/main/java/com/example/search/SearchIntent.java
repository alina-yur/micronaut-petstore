package com.example.search;

import com.example.catalog.PetType;
import com.example.catalog.ProductType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

record SearchIntent(PetType petType, ProductType productType) {

    private static final Map<String, PetType> PET_KEYWORDS = Map.ofEntries(
            Map.entry("cat", PetType.CAT), Map.entry("cats", PetType.CAT), Map.entry("kitten", PetType.CAT),
            Map.entry("dog", PetType.DOG), Map.entry("dogs", PetType.DOG), Map.entry("puppy", PetType.DOG),
            Map.entry("fish", PetType.FISH), Map.entry("aquarium", PetType.FISH),
            Map.entry("rabbit", PetType.RABBIT), Map.entry("bunny", PetType.RABBIT),
            Map.entry("hamster", PetType.HAMSTER));

    private static final Map<String, ProductType> TYPE_KEYWORDS = Map.ofEntries(
            Map.entry("food", ProductType.FOOD), Map.entry("treat", ProductType.FOOD),
            Map.entry("treats", ProductType.FOOD), Map.entry("chews", ProductType.FOOD),
            Map.entry("toy", ProductType.TOY), Map.entry("toys", ProductType.TOY),
            Map.entry("laser", ProductType.TOY), Map.entry("health", ProductType.HEALTH),
            Map.entry("dental", ProductType.HEALTH), Map.entry("supplement", ProductType.HEALTH),
            Map.entry("brush", ProductType.GROOMING), Map.entry("grooming", ProductType.GROOMING),
            Map.entry("tank", ProductType.HABITAT), Map.entry("tanks", ProductType.HABITAT),
            Map.entry("habitat", ProductType.HABITAT), Map.entry("bed", ProductType.HABITAT));

    static SearchIntent parse(String query) {
        List<String> tokens = Arrays.stream(query.toLowerCase(Locale.ROOT).split("[^a-z]+"))
                .filter(token -> !token.isBlank())
                .toList();
        return new SearchIntent(resolve(tokens, PET_KEYWORDS), resolve(tokens, TYPE_KEYWORDS));
    }

    private static <T> T resolve(List<String> tokens, Map<String, T> keywords) {
        return tokens.stream().map(keywords::get).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
