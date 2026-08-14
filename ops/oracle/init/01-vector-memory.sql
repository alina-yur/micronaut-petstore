-- Runs once as SYS when the local database is first created. HNSW indexes
-- require a vector pool; the PETSTORE Flyway user intentionally cannot alter
-- database-wide settings.
ALTER SYSTEM SET VECTOR_MEMORY_SIZE = 256M SCOPE = SPFILE;
SHUTDOWN IMMEDIATE;
STARTUP;
ALTER PLUGGABLE DATABASE ALL OPEN;
