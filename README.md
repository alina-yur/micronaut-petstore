# Micronaut Petstore Vector Search

A native-ready pet-store application built with Micronaut 5, Oracle Database vector search, and OpenAI embeddings. It includes a responsive browser UI, typed HTTP endpoints, compile-time Micronaut Data repositories, Flyway migrations, catalog seeding, health checks, and GraalVM Native Image packaging.

The older sample was rebuilt rather than directly ported from `oracle-database-vector-search`: the product/search behavior is retained, while the application follows Micronaut's compile-time DI, configuration, serialization, HTTP client, validation, Data JDBC, and AOT conventions.

## Run the UI in preview mode

Preview mode requires no database or API key and displays a representative catalog:

```bash
./mvnw mn:run
```

Open <http://localhost:8080>. Live semantic search stays disabled until Oracle and the embedding provider are configured.

## Run with Oracle vector search

Requirements:

- GraalVM JDK 25 for the current Micronaut 5 baseline
- Oracle Database with the `VECTOR` type and vector indexes (Oracle Database 23ai or newer)
- An OpenAI API key with access to `text-embedding-3-small`

Set the connection and enable the database-backed beans:

```bash
export PETSTORE_DATABASE_ENABLED=true
export ORACLE_JDBC_URL='jdbc:oracle:thin:@your-service-name?TNS_ADMIN=/path/to/wallet'
export DB_USERNAME='ADMIN'
export DB_PASSWORD='your-password'
export OPENAI_API_KEY='your-api-key'
./mvnw mn:run
```

For a non-wallet connection, use the appropriate Oracle Thin JDBC URL. `OPENAI_BASE_URL` and `OPENAI_EMBEDDING_MODEL` are optional overrides.

On the first database-backed start, Flyway creates the `products` table and its cosine HNSW index. The seeder embeds and inserts 22 products. Set `PETSTORE_SEED_ENABLED=false` when managing catalog data separately. The Oracle user needs permission to create tables and vector indexes; an HNSW index also requires an adequately sized vector pool.

## HTTP surface

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/` | Responsive pet-store UI |
| `GET` | `/api/status` | Database and semantic-search readiness |
| `GET` | `/api/products` | Catalog (database mode) |
| `GET` | `/api/products/{id}` | Product detail (database mode) |
| `GET` | `/api/search?q=...` | Natural-language vector search (database mode) |
| `GET` | `/health` | Micronaut health endpoint |

Search combines query embeddings and Oracle cosine-nearest-neighbor queries. Lightweight intent extraction adds pet/category filters and progressively relaxes them when a narrow query has no result.

## Test and package

```bash
./mvnw test
./mvnw package
java -jar target/micronaut-petstore-1.0.0.jar
```

Build and run the native executable:

```bash
./mvnw package -Dpackaging=native-image
./target/micronaut-petstore
```

Runtime environment variables are read when either artifact starts, so the same binary can run in preview mode or against Oracle.

## Project layout

- `src/main/java/com/example/catalog` — Oracle entity, repository, catalog API, and seed data
- `src/main/java/com/example/embedding` — typed embedding HTTP client and vector conversion
- `src/main/java/com/example/search` — intent-aware semantic search
- `src/main/resources/db/migration` — Oracle DDL and HNSW vector index
- `src/main/resources/public` — dependency-free responsive UI

Configuration lives in `src/main/resources/application.properties`. No credentials are committed.
