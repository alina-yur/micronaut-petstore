# Micronaut Petstore Vector Search

A native-ready pet-store application built with Micronaut 5, Oracle Database vector search, and OpenAI embeddings. It includes a responsive browser UI, typed HTTP endpoints, compile-time Micronaut Data repositories, Flyway migrations, catalog seeding, health checks, and GraalVM Native Image packaging.

The older sample was rebuilt rather than directly ported from `oracle-database-vector-search`: the product/search behavior is retained, while the application follows Micronaut's compile-time DI, configuration, serialization, HTTP client, validation, Data JDBC, and AOT conventions.

## Run with Oracle vector search

For the shared-credentials ADB/local fallback design and conference checklist,
see [readme-db.md](readme-db.md).

Requirements:

- GraalVM JDK 25 for the current Micronaut 5 baseline
- Podman with a Compose provider; macOS also requires a running Podman machine
- Oracle Database with the `VECTOR` type and vector indexes (Oracle Database 23ai or newer)
- An OpenAI API key with access to `text-embedding-3-small`

The application starts in database-backed mode, connects to ADB by default,
and uses the isolated `PETSTORE` schema:

```bash
export ORACLE_JDBC_URL='jdbc:oracle:thin:@your-adb-connection'
export DB_PASSWORD='your-petstore-password'
export OPENAI_API_KEY='your-openai-key'
./target/micronaut-petstore
```

`DB_USERNAME` defaults to `PETSTORE`.

### Switch to a local Oracle database

Start the included persistent `gvenzl/oracle-free` container and activate
Micronaut's embedded `local` configuration:

```bash
export DB_PASSWORD='your-petstore-password'
export OPENAI_API_KEY='your-openai-key'
podman compose up -d
until [ "$(podman inspect --format '{{.State.Health.Status}}' micronaut-petstore-oracle)" = healthy ]; do sleep 5; done
MICRONAUT_ENVIRONMENTS=local ./target/micronaut-petstore
```

The container creates `PETSTORE` with the current `DB_PASSWORD`, persists its
data, and exposes `FREEPDB1` at `localhost:1521`. Local mode ignores the ADB
URL, so no variables need to be unset when switching.

### Run the UI without a database

The browser preview catalog remains available only when explicitly requested:

```bash
PETSTORE_DATABASE_ENABLED=false ./mvnw mn:run
```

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

Native executables are specific to their operating system and CPU architecture;
build once on each target platform. The JAR is portable across Linux and macOS
when a compatible JDK is installed.

Runtime environment variables are read when either artifact starts, so the same binary can run against ADB, a local Oracle database, or explicit preview mode.

## Project layout

- `src/main/java/com/example/catalog` — Oracle entity, repository, catalog API, and seed data
- `src/main/java/com/example/embedding` — typed embedding HTTP client and vector conversion
- `src/main/java/com/example/search` — intent-aware semantic search
- `src/main/resources/db/migration` — Oracle DDL and HNSW vector index
- `src/main/resources/public` — dependency-free responsive UI

Configuration lives in `src/main/resources/application.properties`. No credentials are committed.
