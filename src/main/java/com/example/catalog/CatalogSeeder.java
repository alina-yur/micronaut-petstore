package com.example.catalog;

import com.example.embedding.EmbeddingService;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.event.StartupEvent;
import io.micronaut.runtime.event.annotation.EventListener;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.List;

@Singleton
@Requires(property = "petstore.database.enabled", value = "true")
@Requires(property = "petstore.seed.enabled", value = "true")
public class CatalogSeeder {

    private static final Logger LOG = LoggerFactory.getLogger(CatalogSeeder.class);

    private final ProductRepository repository;
    private final EmbeddingService embeddingService;

    public CatalogSeeder(ProductRepository repository, EmbeddingService embeddingService) {
        this.repository = repository;
        this.embeddingService = embeddingService;
    }

    @EventListener
    void seed(StartupEvent ignored) {
        if (repository.count() > 0) {
            return;
        }
        List<SeedProduct> seeds = SeedProduct.catalog();
        List<io.micronaut.data.model.vector.Vector> embeddings = embeddingService.embedAll(
                seeds.stream().map(SeedProduct::embeddingText).toList());

        List<Product> products = java.util.stream.IntStream.range(0, seeds.size())
                .mapToObj(index -> seeds.get(index).toProduct(embeddings.get(index)))
                .toList();
        repository.saveAll(products);
        LOG.info("Seeded {} Oracle vector-search products", products.size());
    }

    record SeedProduct(String sku, String name, String description, String price, int stock,
                       PetType petType, ProductType productType) {

        String embeddingText() {
            return "%s. %s. For %s. Category %s."
                    .formatted(name, description, petType.name().toLowerCase(), productType.name().toLowerCase());
        }

        Product toProduct(io.micronaut.data.model.vector.Vector embedding) {
            return new Product(sku, name, description, new BigDecimal(price), stock,
                    petType, productType, embedding);
        }

        static List<SeedProduct> catalog() {
            return List.of(
                    product("DOG-HEALTH-001", "Labrador Bark Control Chews", "Calming daily chews for excitable medium and large dogs.", "15.00", 22, PetType.DOG, ProductType.HEALTH),
                    product("DOG-TOY-001", "Heavy Duty Rope for Large Breeds", "A durable cotton rope for tugging, fetching, and energetic play.", "12.00", 31, PetType.DOG, ProductType.TOY),
                    product("DOG-FOOD-001", "Grain-Free Beef Dog Food", "High-protein beef recipe for active adult dogs.", "24.00", 18, PetType.DOG, ProductType.FOOD),
                    product("DOG-FOOD-002", "Peanut Butter Training Treats", "Small soft rewards suited to puppy and adult dog training.", "9.00", 45, PetType.DOG, ProductType.FOOD),
                    product("DOG-HEALTH-002", "Dental Sticks for Small Dogs", "Daily dental chews sized for small mouths.", "13.00", 28, PetType.DOG, ProductType.HEALTH),
                    product("DOG-GROOM-001", "Double-Coat Deshedding Brush", "A gentle grooming tool for thick and double-coated dogs.", "16.00", 14, PetType.DOG, ProductType.GROOMING),
                    product("DOG-HOME-001", "Cooling Travel Mat", "A foldable cooling bed for warm days and summer travel.", "28.00", 12, PetType.DOG, ProductType.HABITAT),
                    product("CAT-TOY-001", "Silent Laser Pointer for Kittens", "A quiet rechargeable laser toy for curious indoor cats.", "8.00", 37, PetType.CAT, ProductType.TOY),
                    product("CAT-GROOM-001", "Long-Hair Cat Brush", "A soft slicker brush that detangles long cat coats.", "11.00", 19, PetType.CAT, ProductType.GROOMING),
                    product("CAT-FOOD-001", "Gourmet Tuna Souffle", "A tender tuna wet-food recipe for discerning adult cats.", "18.00", 24, PetType.CAT, ProductType.FOOD),
                    product("CAT-FOOD-002", "Chicken Soup for Senior Cats", "Hydrating chicken recipe with a soft texture for older cats.", "12.00", 16, PetType.CAT, ProductType.FOOD),
                    product("CAT-TOY-002", "Catnip Mouse Toy", "A refillable catnip mouse for stalking and pouncing games.", "7.00", 42, PetType.CAT, ProductType.TOY),
                    product("CAT-HEALTH-001", "Urinary Support Chews", "Chicken-flavored urinary tract support for adult cats.", "14.00", 20, PetType.CAT, ProductType.HEALTH),
                    product("CAT-HOME-001", "Indoor Window Perch", "A padded suction-mounted window bed for indoor cats.", "32.00", 9, PetType.CAT, ProductType.HABITAT),
                    product("FISH-HOME-001", "Starter Aquarium", "A compact glass tank for small freshwater fish.", "48.00", 8, PetType.FISH, ProductType.HABITAT),
                    product("FISH-FOOD-001", "Tropical Community Flakes", "Balanced floating flakes for tropical community fish.", "6.00", 50, PetType.FISH, ProductType.FOOD),
                    product("FISH-HEALTH-001", "Freshwater Conditioner", "Tap-water conditioner that protects freshwater fish.", "11.00", 26, PetType.FISH, ProductType.HEALTH),
                    product("FISH-HOME-002", "Quiet Bubble Filter", "A low-noise filter for small and medium fish tanks.", "22.00", 17, PetType.FISH, ProductType.HABITAT),
                    product("RABBIT-FOOD-001", "Timothy Hay Bites", "High-fiber hay treats for rabbits and bunnies.", "8.00", 34, PetType.RABBIT, ProductType.FOOD),
                    product("RABBIT-HOME-001", "Woven Grass Hideaway", "An edible woven shelter for resting rabbits.", "25.00", 11, PetType.RABBIT, ProductType.HABITAT),
                    product("HAMSTER-TOY-001", "Silent Exercise Wheel", "A stable quiet wheel for nighttime hamster exercise.", "19.00", 15, PetType.HAMSTER, ProductType.TOY),
                    product("HAMSTER-HOME-001", "Paper Nesting Habitat", "Dust-free paper bedding for burrowing hamsters.", "10.00", 40, PetType.HAMSTER, ProductType.HABITAT));
        }

        private static SeedProduct product(String sku, String name, String description, String price,
                                           int stock, PetType petType, ProductType productType) {
            return new SeedProduct(sku, name, description, price, stock, petType, productType);
        }
    }
}
