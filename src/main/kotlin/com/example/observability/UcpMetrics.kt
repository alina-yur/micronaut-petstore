package com.example.observability

import io.micrometer.core.instrument.Gauge
import io.micrometer.core.instrument.MeterRegistry
import io.micronaut.context.annotation.Context
import io.micronaut.context.annotation.Requires
import jakarta.inject.Singleton
import oracle.ucp.jdbc.PoolDataSource
import java.sql.SQLException
import javax.sql.DataSource

/** Native-safe Oracle UCP gauges; Micrometer's generic JDBC binder cannot inspect this pool. */
@Singleton
@Context
@Requires(property = "petstore.database.enabled", value = "true")
class UcpMetrics(dataSource: DataSource, registry: MeterRegistry) {
    init {
        val pool = unwrap(dataSource)
        gauge(registry, "oracle.ucp.connections.available", "Connections immediately available", pool) { it.availableConnectionsCount.toDouble() }
        gauge(registry, "oracle.ucp.connections.borrowed", "Connections currently borrowed", pool) { it.borrowedConnectionsCount.toDouble() }
        gauge(registry, "oracle.ucp.connections.min", "Configured minimum pool size", pool) { it.minPoolSize.toDouble() }
        gauge(registry, "oracle.ucp.connections.max", "Configured maximum pool size", pool) { it.maxPoolSize.toDouble() }
    }

    private fun unwrap(dataSource: DataSource): PoolDataSource = if (dataSource is PoolDataSource) dataSource else try { dataSource.unwrap(PoolDataSource::class.java) } catch (error: SQLException) { throw IllegalStateException("Oracle UCP datasource is not available", error) }
    private fun gauge(registry: MeterRegistry, name: String, description: String, pool: PoolDataSource, value: (PoolDataSource) -> Double) = Gauge.builder(name, pool) { source -> try { value(source) } catch (_: SQLException) { Double.NaN } }.description(description).tag("pool", "default").register(registry)
}
