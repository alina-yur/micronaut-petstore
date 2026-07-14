package com.example;

import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.runtime.EmbeddedApplication;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MicronautTest
class MicronautPetstoreTest {

    @Inject
    EmbeddedApplication<?> application;

    @Inject
    @Client("/")
    HttpClient client;

    @Test
    void startsInPreviewModeAndServesTheUi() {
        assertTrue(application.isRunning());

        var response = client.toBlocking().exchange(HttpRequest.GET("/"), String.class);
        assertEquals(HttpStatus.OK, response.status());
        assertTrue(response.body().contains("Find what your pet"));
    }

    @Test
    void reportsOptionalIntegrationsAsDisabled() {
        StatusController.Status status = client.toBlocking().retrieve("/api/status", StatusController.Status.class);

        assertFalse(status.databaseEnabled());
        assertFalse(status.searchReady());
    }
}
