# Micronaut Petstore Vector Search

A native-ready Kotlin pet-store application built with Micronaut 5, Micronaut LangChain4j, Oracle Database vector search, and a transactional order desk. It includes a responsive browser UI, typed HTTP endpoints, compile-time Micronaut Data repositories, Flyway migrations, catalog and Zürich store seeding, health checks, OpenTelemetry/Micrometer instrumentation, coroutines at the blocking integration boundary, and GraalVM Native Image packaging.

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
env -u DATASOURCES_DEFAULT_URL \
    -u DATASOURCES_DEFAULT_USERNAME \
    -u DATASOURCES_DEFAULT_PASSWORD \
    -u ORACLE_JDBC_URL \
    MICRONAUT_ENVIRONMENTS=local ./target/micronaut-petstore
```

The container creates `PETSTORE` with the current `DB_PASSWORD`, persists its
data, and exposes `FREEPDB1` at `localhost:1521`. Micronaut-native
`DATASOURCES_DEFAULT_*` environment variables have higher precedence than
profile configuration, so the command explicitly removes ambient ADB
overrides for the local process.

### Run the UI without a database

The browser preview catalog remains available only when explicitly requested:

```bash
PETSTORE_DATABASE_ENABLED=false ./mvnw mn:run
```

For Autonomous Database without a wallet, use a TCPS connect descriptor supplied by your database deployment, for example:

```bash
export ORACLE_JDBC_URL='jdbc:oracle:thin:@(description=(retry_count=20)(retry_delay=3)(address=(protocol=tcps)(port=1522)(host=your-adb-host))(connect_data=(service_name=your_service_high.adb.oraclecloud.com))(security=(ssl_server_dn_match=yes)))'
```

This project does not require `TNS_ADMIN` or an Oracle wallet. Wallet and key filenames are ignored only to prevent accidental commits if someone uses them independently.

On the first database-backed start, Flyway creates the `products` table and its cosine HNSW index. The seeder embeds and inserts 22 products. Set `PETSTORE_SEED_ENABLED=false` when managing catalog data separately. The Oracle user needs permission to create tables and vector indexes; an HNSW index also requires an adequately sized vector pool.

## HTTP surface

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/` | Responsive pet-store UI |
| `GET` | `/api/status` | Database and semantic-search readiness |
| `GET` | `/api/products` | Catalog (database mode) |
| `GET` | `/api/products/{id}` | Product detail (database mode) |
| `GET` | `/api/search?q=...&latitude=...&longitude=...` | Natural-language vector search with closest stocked Zürich store (database mode) |
| `POST` | `/api/orders/quote` | Re-price requested SKUs from current database rows |
| `POST` | `/api/orders` | Place an explicitly confirmed, idempotent order in one transaction |
| `GET` | `/api/orders/{orderNumber}` | Read an order and immutable line-item snapshots |
| `GET` | `/health` | Micronaut health endpoint |
| `GET` | `/prometheus` | Prometheus metrics, including order outcomes and latency |

Search combines LangChain4j-managed OpenAI query embeddings and Oracle cosine-nearest-neighbor queries. Lightweight intent extraction adds pet/category filters and progressively relaxes them when a narrow query has no result. Each semantic result is then paired with the closest fictional Zürich store that has independent in-stock inventory. Browser geolocation is optional; central Zürich is the deterministic fallback.

## Transactional orders

Order placement is intentionally kept outside any model-controlled mutation path:

1. The client must send `confirmed: true` and an 8–64 character idempotency key.
2. Java normalizes duplicate line items and sorts SKUs so concurrent transactions acquire locks consistently.
3. `SELECT ... FOR UPDATE` locks each product row. Prices and stock come only from those locked rows.
4. `@OracleTransactional(priority = HIGH)` inserts the order and line snapshots, decrements inventory, and commits once.
5. A unique idempotency constraint makes retries safe; a concurrent loser rolls back and returns the winning order.

The request accepts optional delivery latitude/longitude and the order lifecycle includes `ASSIGNING_DRIVER`. That is the deliberate seam for a later Oracle Spatial nearby-driver search; no driver assignment is invented in this version.

Example request:

```json
{
  "idempotencyKey": "checkout-20260714-001",
  "customer": {"name": "Demo User", "email": "demo@example.com"},
  "delivery": {"address": "Main Street 1, Zurich", "latitude": 47.3769, "longitude": 8.5417},
  "items": [{"sku": "DOG-TOY-001", "quantity": 2}],
  "confirmed": true
}
```

## Native observability lab

The application uses library and compile-time instrumentation—there is no Java agent—so the same telemetry works in the JVM and Native Image:

- Micrometer Prometheus metrics for HTTP, runtime, order counts, replays, rejections, and transaction latency histograms
- OpenTelemetry HTTP server/client traces, custom quote/placement spans, JDBC query spans, and direct Oracle UCP pool gauges
- OTLP logs with trace/span correlation, while console logs remain readable and avoid customer details and request bodies
- Grafana Alloy, Prometheus, Tempo, Loki, and a provisioned Grafana dashboard with metrics, traces, and correlated logs

The container stack is deliberately pinned and has no environment-variable tag overrides:

| Component | Version |
|---|---:|
| Grafana Alloy | 1.17.1 |
| Prometheus | 3.13.1 |
| Tempo | 2.10.0 |
| Loki | 3.7.3 |
| Grafana | 13.1.0 |

Start the local visualization stack with Podman on macOS:

```bash
podman machine start
podman compose -f observability/compose.yaml up -d
```

`docker compose` can be substituted on a Docker host.

Build the observability-enabled native executable with the dedicated Maven profile, then run it normally:

```bash
./mvnw clean package -Pnative-observability
./target/micronaut-petstore
```

The profile bakes `otlp` in as the default trace and log exporter. The executable sends OTLP to `http://localhost:4318` by default, so it needs no observability export statements. Environment variables can still override those defaults when needed. Database and API credentials remain runtime settings and are never built into the executable.

Stop the visualization stack with:

```bash
podman compose -f observability/compose.yaml down
```

The equivalent manual setup for the standard native or JVM artifact is:

```bash
export OTEL_TRACES_EXPORTER=otlp
export OTEL_LOGS_EXPORTER=otlp
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318
./mvnw mn:run
# or: ./target/micronaut-petstore
```

Open Grafana at <http://localhost:3000/d/petstore-overview>. Alloy diagnostics are at <http://localhost:12345>, Prometheus at <http://localhost:9090>, Tempo at <http://localhost:3200>, and Loki at <http://localhost:3100>.

Telemetry export is off by default, so preview mode never requires the stack. `/health` and `/prometheus` spans are excluded to keep traces useful. Prometheus scrapes the host application at `host.docker.internal:8080`; change `observability/prometheus/prometheus.yml` when running the app elsewhere.

## Conference preflight

Use the observability-enabled Native Image on port 8080 so Prometheus reaches the same process the audience sees:

```bash
podman machine start
podman compose -f observability/compose.yaml up -d
./mvnw clean package -Pnative-observability

export PETSTORE_DATABASE_ENABLED=true
export PETSTORE_SEED_ENABLED=true
export ORACLE_JDBC_URL='your-walletless-tcps-url'
export DB_USERNAME='your-user'
export DB_PASSWORD='your-password'
export OPENAI_API_KEY='your-key'
./target/micronaut-petstore
```

Before presenting, verify:

```bash
curl -fsS http://localhost:8080/health
curl -fsS http://localhost:8080/api/status
curl -fsS --get --data-urlencode 'q=quiet toy for a hamster at night' \
  http://localhost:8080/api/search
curl -fsS http://localhost:8080/prometheus | grep oracle_ucp
```

Open the store at <http://localhost:8080> and the provisioned dashboard at <http://localhost:3000/d/petstore-overview>. The deterministic search prompt above should return `HAMSTER-TOY-001` (Silent Exercise Wheel), demonstrating OpenAI embeddings plus Oracle Database cosine vector search. Place an order from the UI to populate the order, JDBC, trace, and correlated-log panels.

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

- `src/main/kotlin/com/example/catalog` — Oracle entity, repository, catalog API, and seed data
- `src/main/kotlin/com/example/embedding` — LangChain4j embedding model boundary and vector conversion
- `src/main/kotlin/com/example/search` — coroutine-based intent-aware semantic and local-store search
- `src/main/kotlin/com/example/location` — fictional Zürich stores and per-store stock
- `src/main/kotlin/com/example/order` — locked inventory, transactional ordering, idempotency, and order API
- `src/main/resources/db/migration` — Oracle DDL and HNSW vector index
- `src/main/resources/public` — dependency-free responsive UI
- `observability` — Alloy, Prometheus, Tempo, Loki, Grafana provisioning, and the order dashboard

Configuration lives in `src/main/resources/application.properties`. No credentials are committed.
