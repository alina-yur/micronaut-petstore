# ADB and local Oracle setup

The same platform-specific executable supports two database targets:

```bash
# Autonomous Database (default)
./target/micronaut-petstore

# Local Oracle fallback
env -u DATASOURCES_DEFAULT_URL \
    -u DATASOURCES_DEFAULT_USERNAME \
    -u DATASOURCES_DEFAULT_PASSWORD \
    -u ORACLE_JDBC_URL \
    MICRONAUT_ENVIRONMENTS=local ./target/micronaut-petstore
```

Both targets use an isolated Oracle user/schema named `PETSTORE`. They may use
the same password without sharing tables or data.

## ADB

Create the application user once while connected as an ADB administrator:

```sql
CREATE USER PETSTORE
  IDENTIFIED BY "choose-a-password"
  DEFAULT TABLESPACE DATA
  QUOTA UNLIMITED ON DATA;

GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE TO PETSTORE;
```

Export the connection settings and run the application:

```bash
export ORACLE_JDBC_URL='jdbc:oracle:thin:@your-adb-connection'
export DB_PASSWORD='your-petstore-password'
export OPENAI_API_KEY='your-openai-key'
./target/micronaut-petstore
```

`DB_USERNAME` defaults to `PETSTORE`.

## Local Oracle

The included Compose stack uses [`gvenzl/oracle-free:23`](https://hub.docker.com/r/gvenzl/oracle-free),
creates `PETSTORE` automatically, and stores the database in the named volume
`micronaut-petstore-oradata`.

On first initialization, the container enables a 256 MB vector pool as `SYS`.
Flyway then manages only the `PETSTORE` schema and its HNSW index.

The image supports both `amd64` and `arm64`, including Apple Silicon. Podman and
a Compose provider are required. On macOS, start the Podman virtual machine
first:

```bash
# First-time CLI setup only; Podman Desktop may already have done this.
podman machine init
podman machine start
```

On either Linux or macOS, export the shared application password, then start
and wait for Oracle:

```bash
export DB_PASSWORD='your-petstore-password'
podman compose up -d
until [ "$(podman inspect --format '{{.State.Health.Status}}' micronaut-petstore-oracle)" = healthy ]; do sleep 5; done
```

Then run the same executable with the local profile:

```bash
export OPENAI_API_KEY='your-openai-key'
env -u DATASOURCES_DEFAULT_URL \
    -u DATASOURCES_DEFAULT_USERNAME \
    -u DATASOURCES_DEFAULT_PASSWORD \
    -u ORACLE_JDBC_URL \
    MICRONAUT_ENVIRONMENTS=local ./target/micronaut-petstore
```

Local mode connects to `jdbc:oracle:thin:@localhost:1521/FREEPDB1`. The launch
command removes generic datasource and ADB variables because environment
properties take precedence over Micronaut profile files.

The first application start runs Flyway migrations and seeds the catalog.
Seeding and semantic searches require `OPENAI_API_KEY` and network access.
Prepare the local fallback once before a conference; later starts reuse the
persistent database and its precomputed product embeddings.

## Operate the local database

```bash
# Inspect status and logs
podman compose ps
podman compose logs -f database

# Stop and restart without losing data
podman compose stop
podman compose start
until [ "$(podman inspect --format '{{.State.Health.Status}}' micronaut-petstore-oracle)" = healthy ]; do sleep 5; done

# Remove the container while preserving data
podman compose down
```

To delete all local database data and initialize a clean `PETSTORE` schema:

```bash
podman compose down --volumes
podman compose up -d
until [ "$(podman inspect --format '{{.State.Health.Status}}' micronaut-petstore-oracle)" = healthy ]; do sleep 5; done
```

## Verify

With the application running:

```bash
curl --fail http://localhost:8080/health
curl --fail http://localhost:8080/api/status
curl --fail http://localhost:8080/api/products
```

The same native executable can switch between ADB and local Oracle at runtime;
no recompilation is required when switching databases. Native executables must
still be built separately for each operating system and CPU architecture.
