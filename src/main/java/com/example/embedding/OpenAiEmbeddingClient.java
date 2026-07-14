package com.example.embedding;

import io.micronaut.http.HttpHeaders;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.client.annotation.Client;

@Client(id = "openai")
public interface OpenAiEmbeddingClient {

    @Post("/v1/embeddings")
    EmbeddingResponse create(@Header(HttpHeaders.AUTHORIZATION) String authorization,
                             @Body EmbeddingRequest request);
}
