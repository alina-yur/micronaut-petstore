# Micronaut Petstore handoff

Date: 2026-08-14 (GMT)

## Outcome

Commit `90581aa932a178ac0b0c2c607dd690cdc7f90cd2` was incorporated into local `main` as commit `08c97d2`. The application is now Kotlin-based and includes Micronaut LangChain4j embeddings, Oracle vector search, Zurich store recommendations, transactional/idempotent ordering, metrics/tracing configuration, and GraalVM Native Image metadata.

The exact final working tree was compiled, tested, built as a Native Image, and smoke-tested against both local Oracle and the configured Autonomous Database.

## Integration decisions

- Accepted the Kotlin implementation from the review commit and removed the replaced Java implementation.
- Preserved current `main` defaults that enable the database and disable Oracle client info.
- Kept Flyway. It remains the single versioned source for schema evolution across ADB and local Oracle.
- Kept Micronaut Data as the database/vector-query layer and used Micronaut LangChain4j's injected `EmbeddingModel` for OpenAI embeddings.
- Kept the order API outside any model-controlled mutation path.

## Fixes made after integration

### Legacy Flyway baseline repair

An existing local schema contained product tables but no dedicated Flyway history. `baseline-version=3` marked the order migration as applied even though `orders` and `order_items` did not exist. This caused `/api/orders` to return ORA-00942.

Fixes:

- Changed the legacy baseline from V3 to V2 in `application.properties`.
- Added `V5__repair_missing_order_tables.sql`, an idempotent forward migration for databases already incorrectly marked at V3/V4.
- V5 was successfully applied to both live targets.

### Local/ADB configuration isolation

`MICRONAUT_ENVIRONMENTS=local` does not override ambient `DATASOURCES_DEFAULT_*` environment variables because environment properties have higher precedence than profile files. The first attempted local run therefore connected to ADB.

The documented local command now removes these overrides explicitly:

```bash
env -u DATASOURCES_DEFAULT_URL \
    -u DATASOURCES_DEFAULT_USERNAME \
    -u DATASOURCES_DEFAULT_PASSWORD \
    -u ORACLE_JDBC_URL \
    MICRONAUT_ENVIRONMENTS=local ./target/micronaut-petstore
```

### Catalog and store seeding

- Restored the six products omitted during the Kotlin conversion, bringing a fresh seed catalog back to the documented 22 products.
- Added explicit startup ordering so catalog seeding precedes store-inventory seeding.
- Made store seeding repair missing inventory rows instead of returning whenever stores already exist.

## Verification performed

### Build and tests

- `./mvnw test`: passed.
- Current automated suite: 1 test, `StoreLocatorTest`.
- `./mvnw package -Dpackaging=native-image`: passed.
- GraalVM: Oracle GraalVM 25.1.3 / Java 25.0.3.
- Final native executable: `target/micronaut-petstore`, 194,620,408 bytes (185.60 MiB reported by Native Image).
- Native build time: approximately 2 minutes 56 seconds.

### Local Oracle native verification

Target: `jdbc:oracle:thin:@localhost:1521/FREEPDB1`, schema `PETSTORE`, Oracle 23.26.

Verified:

- Flyway validated six migrations and schema reached V5.
- `/health` returned `UP`.
- `/api/status` reported database, embeddings, and search ready.
- Catalog API responded successfully.
- Semantic query `quiet toy for a hamster at night` returned `HAMSTER-TOY-001` and a stocked Zurich store.
- Order quote returned available with subtotal 12.
- Order placement succeeded and an identical retry returned the same order number.
- Product stock decreased exactly once.
- Order retrieval succeeded.
- Prometheus HTTP metrics and `oracle_ucp_*` gauges were present.

Local verification order:

- Order: `ORD-4DE0136F5A2E4127`
- Idempotency key: `native-local-90581aa`
- SKU: `DOG-TOY-001`, quantity 1
- Stock changed from 31 to 30

The persistent local database container remains running and healthy.

### ADB native verification

The configured Micronaut-native datasource environment selected schema `MICRONAUTADMIN` rather than the README's default `PETSTORE`. No credentials or connection secrets were written to this file.

Verified:

- Flyway validated six migrations and schema reached V5.
- `/health` returned `UP`.
- Catalog returned 22 products.
- Semantic query `quiet toy for a hamster at night` returned `HAMSTER-TOY-001` and a stocked Zurich store.
- Order quote returned available with subtotal 12.
- Order placement succeeded and an identical retry returned the same order number.
- Product stock decreased exactly once.
- Native HTTP metrics were present.

ADB verification order:

- Order: `ORD-5BC0949CF8CD4217`
- Idempotency key: `native-adb-90581aa`
- SKU: `DOG-TOY-001`, quantity 1
- Stock changed from 29 to 28

All application processes used for verification were stopped afterward.

## Current Git state

- Branch: `main`
- `main` is one committed change ahead of `origin/main`: `08c97d2`.
- The post-integration fixes described above are still uncommitted in the working tree.
- `HANDOFF.md` is intentionally no longer ignored so it can be committed.
- A safety stash remains: `stash@{0}: pre-90581aa draft LangChain4j and TODO`.
- The stash predates the Kotlin integration and overlaps with implemented work; do not apply it blindly.

Recommended next commands after reviewing the diff:

```bash
git add .
git commit -m "Repair migrations and finalize native database support"
git push origin main
```

## Remaining follow-ups

- Automated coverage is now too small after the Java-to-Kotlin rewrite. Port/add tests for semantic filter relaxation, embedding failures, seeding repair, quotes, idempotency, and insufficient stock.
- Decide whether production/demo configuration should use `PETSTORE` or the ambient `MICRONAUTADMIN` ADB schema, then align environment setup and README wording.
- Native Flyway logs warn that `/db/migration` cannot be scanned using the `resource` protocol, but the static native resource feature still found, validated, and applied all six migrations successfully.
- Native Image reports upstream/deprecation warnings for Micronaut/OkHttp/Oracle metadata; these did not block the build or runtime tests.
- The local persistent database was originally seeded with 16 products. Fresh schemas now seed 22; existing schemas are intentionally not backfilled with additional products by the current all-or-nothing catalog seeder.
