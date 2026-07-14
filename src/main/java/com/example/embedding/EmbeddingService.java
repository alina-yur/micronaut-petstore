package com.example.embedding;

import io.micronaut.context.annotation.Value;
import io.micronaut.data.model.vector.Vector;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.exceptions.HttpStatusException;
import jakarta.inject.Singleton;

import java.util.Comparator;
import java.util.List;

@Singleton
public class EmbeddingService {

    public static final int DIMENSIONS = 1536;

    private final OpenAiEmbeddingClient client;
    private final String apiKey;
    private final String model;

    public EmbeddingService(OpenAiEmbeddingClient client,
                            @Value("${openai.api-key:}") String apiKey,
                            @Value("${openai.embedding-model:text-embedding-3-small}") String model) {
        this.client = client;
        this.apiKey = apiKey;
        this.model = model;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public Vector embed(String text) {
        return embedAll(List.of(text)).getFirst();
    }

    public List<Vector> embedAll(List<String> texts) {
        if (!isConfigured()) {
            throw new HttpStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Semantic search requires OPENAI_API_KEY");
        }
        EmbeddingResponse response = client.create("Bearer " + apiKey,
                new EmbeddingRequest(texts, model, "float", DIMENSIONS));
        if (response == null || response.data() == null || response.data().size() != texts.size()) {
            throw new HttpStatusException(HttpStatus.BAD_GATEWAY,
                    "The embedding provider returned an incomplete response");
        }
        return response.data().stream()
                .sorted(Comparator.comparingInt(EmbeddingResponse.EmbeddingData::index))
                .map(data -> Vector.of(toArray(data.embedding())))
                .toList();
    }

    private static float[] toArray(List<Float> values) {
        if (values == null || values.size() != DIMENSIONS) {
            throw new HttpStatusException(HttpStatus.BAD_GATEWAY,
                    "The embedding provider returned an unexpected vector dimension");
        }
        float[] result = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i);
        }
        return result;
    }
}
