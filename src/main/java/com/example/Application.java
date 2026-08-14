package com.example;

import io.micronaut.runtime.Micronaut;

public class Application {

    public static void main(String[] args) {
        Micronaut.build(args)
            .mainClass(Application.class)
            // Shared demo shells may export generic datasource settings for a
            // different application. This app resolves its connection from
            // ORACLE_* and DB_* variables instead.
            .environmentVariableExcludes(
                "DATASOURCES_DEFAULT_URL",
                "DATASOURCES_DEFAULT_USERNAME",
                "DATASOURCES_DEFAULT_PASSWORD"
            )
            .start();
    }
}
