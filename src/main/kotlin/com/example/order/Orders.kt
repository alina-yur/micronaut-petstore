package com.example.order

import com.example.catalog.ProductRepository
import io.micronaut.context.annotation.Requires
import io.micronaut.core.annotation.Nullable
import io.micronaut.data.annotation.*
import io.micronaut.data.jdbc.annotation.JdbcRepository
import io.micronaut.data.model.query.builder.sql.Dialect
import io.micronaut.data.repository.CrudRepository
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.*
import io.micronaut.http.exceptions.HttpStatusException
import io.micronaut.scheduling.TaskExecutors
import io.micronaut.scheduling.annotation.ExecuteOn
import io.micronaut.serde.annotation.Serdeable
import io.micronaut.transaction.annotation.OracleTransactional
import io.swagger.v3.oas.annotations.Operation
import jakarta.inject.Singleton
import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.math.BigDecimal
import java.time.Instant
import java.util.Locale
import java.util.UUID

enum class OrderStatus { CONFIRMED, ASSIGNING_DRIVER, OUT_FOR_DELIVERY, DELIVERED, CANCELLED }

@MappedEntity("orders") data class Order(
    @field:Id @field:GeneratedValue(GeneratedValue.Type.IDENTITY) @field:Nullable val id: Long? = null,
    val orderNumber: String, val idempotencyKey: String, val customerName: String, val customerEmail: String, val deliveryAddress: String,
    @field:Nullable val deliveryLatitude: BigDecimal? = null, @field:Nullable val deliveryLongitude: BigDecimal? = null,
    val status: OrderStatus, val subtotal: BigDecimal,
    @field:DateCreated @field:Nullable val createdAt: Instant? = null, @field:DateUpdated @field:Nullable val updatedAt: Instant? = null,
)
@MappedEntity("order_items") data class OrderItem(
    @field:Id @field:GeneratedValue(GeneratedValue.Type.IDENTITY) @field:Nullable val id: Long? = null,
    val orderId: Long, val productId: Long, val sku: String, val productName: String, val unitPrice: BigDecimal, val quantity: Int, val lineTotal: BigDecimal,
)

@Requires(property = "petstore.database.enabled", value = "true") @JdbcRepository(dialect = Dialect.ORACLE)
interface OrderRepository : CrudRepository<Order, Long> { fun findByOrderNumber(orderNumber: String): Order?; fun findByIdempotencyKey(idempotencyKey: String): Order? }
@Requires(property = "petstore.database.enabled", value = "true") @JdbcRepository(dialect = Dialect.ORACLE)
interface OrderItemRepository : CrudRepository<OrderItem, Long> { fun findByOrderIdOrderById(orderId: Long): List<OrderItem> }

@Serdeable data class OrderLineRequest(@field:NotBlank @field:Size(max = 64) @field:Pattern(regexp = "[A-Za-z0-9-]+") val sku: String, @field:Min(1) @field:Max(25) val quantity: Int)
@Serdeable data class QuoteRequest(@field:NotEmpty @field:Size(max = 20) val items: List<@Valid OrderLineRequest>)
@Serdeable data class QuoteResponse(val items: List<Line>, val subtotal: BigDecimal, val available: Boolean) { @Serdeable data class Line(val sku: String, val productName: String, val unitPrice: BigDecimal, val quantity: Int, val lineTotal: BigDecimal, val availableStock: Int, val available: Boolean) }
@Serdeable data class PlaceOrderRequest(
    @field:NotBlank @field:Size(min = 8, max = 64) val idempotencyKey: String, @field:Valid val customer: Customer, @field:Valid val delivery: DeliveryLocation, @field:NotEmpty val items: List<@Valid OrderLineRequest>, val confirmed: Boolean,
) { @Serdeable data class Customer(@field:NotBlank val name: String, @field:NotBlank @field:Email val email: String); @Serdeable data class DeliveryLocation(@field:NotBlank val address: String, @field:DecimalMin("-90") @field:DecimalMax("90") val latitude: BigDecimal? = null, @field:DecimalMin("-180") @field:DecimalMax("180") val longitude: BigDecimal? = null) }
@Serdeable data class OrderResponse(val orderNumber: String, val status: OrderStatus, val customerName: String, val deliveryAddress: String, val deliveryLatitude: BigDecimal?, val deliveryLongitude: BigDecimal?, val items: List<Line>, val subtotal: BigDecimal, val createdAt: Instant?) { @Serdeable data class Line(val sku: String, val productName: String, val unitPrice: BigDecimal, val quantity: Int, val lineTotal: BigDecimal) }

private fun normalized(items: List<OrderLineRequest>): List<OrderLineRequest> {
    if (items.isEmpty() || items.size > 20) throw HttpStatusException(HttpStatus.BAD_REQUEST, "An order requires 1 to 20 line items")
    return items.groupBy { it.sku.trim().uppercase(Locale.ROOT) }.map { (sku, lines) -> OrderLineRequest(sku, lines.sumOf { it.quantity }) }.onEach { if (it.quantity !in 1..25) throw HttpStatusException(HttpStatus.BAD_REQUEST, "Maximum quantity per SKU is 25") }.sortedBy(OrderLineRequest::sku)
}

@Singleton @Requires(property = "petstore.database.enabled", value = "true")
class OrderQueryService(private val products: ProductRepository, private val orders: OrderRepository, private val items: OrderItemRepository) {
    fun quote(requested: List<OrderLineRequest>): QuoteResponse { val lines = normalized(requested).map { line -> val product = products.findBySku(line.sku) ?: throw HttpStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Unknown product SKU: ${line.sku}"); val total = product.price * BigDecimal.valueOf(line.quantity.toLong()); QuoteResponse.Line(product.sku, product.name, product.price, line.quantity, total, product.stockAmount, product.stockAmount >= line.quantity) }; return QuoteResponse(lines, lines.fold(BigDecimal.ZERO) { total, line -> total + line.lineTotal }, lines.all(QuoteResponse.Line::available)) }
    fun get(number: String): OrderResponse = response(orders.findByOrderNumber(number) ?: throw HttpStatusException(HttpStatus.NOT_FOUND, "Order not found"))
    fun response(order: Order) = OrderResponse(order.orderNumber, order.status, order.customerName, order.deliveryAddress, order.deliveryLatitude, order.deliveryLongitude, items.findByOrderIdOrderById(requireNotNull(order.id)).map { OrderResponse.Line(it.sku, it.productName, it.unitPrice, it.quantity, it.lineTotal) }, order.subtotal, order.createdAt)
}

@Singleton @Requires(property = "petstore.database.enabled", value = "true")
open class TransactionalOrderWriter(private val products: ProductRepository, private val orders: OrderRepository, private val items: OrderItemRepository) {
    @OracleTransactional(priority = OracleTransactional.Priority.HIGH)
    open fun write(request: PlaceOrderRequest): Order {
        val locked = normalized(request.items).map { line -> val product = products.findBySkuForUpdate(line.sku) ?: throw HttpStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Unknown product SKU: ${line.sku}"); if (product.stockAmount < line.quantity) throw HttpStatusException(HttpStatus.CONFLICT, "Insufficient stock for ${product.sku}"); Triple(product, line.quantity, product.price * BigDecimal.valueOf(line.quantity.toLong())) }
        val order = orders.save(Order(orderNumber = "ORD-" + UUID.randomUUID().toString().replace("-", "").take(16).uppercase(), idempotencyKey = request.idempotencyKey, customerName = request.customer.name.trim(), customerEmail = request.customer.email.trim().lowercase(), deliveryAddress = request.delivery.address.trim(), deliveryLatitude = request.delivery.latitude, deliveryLongitude = request.delivery.longitude, status = OrderStatus.CONFIRMED, subtotal = locked.fold(BigDecimal.ZERO) { total, line -> total + line.third }))
        locked.forEach { (product, quantity, total) -> items.save(OrderItem(orderId = requireNotNull(order.id), productId = requireNotNull(product.id), sku = product.sku, productName = product.name, unitPrice = product.price, quantity = quantity, lineTotal = total)); products.updateStockAmount(requireNotNull(product.id), product.stockAmount - quantity) }
        return order
    }
}

@Singleton @Requires(property = "petstore.database.enabled", value = "true")
class OrderPlacementService(private val writer: TransactionalOrderWriter, private val orders: OrderRepository, private val queries: OrderQueryService) {
    fun place(request: PlaceOrderRequest): OrderResponse { if (!request.confirmed) throw HttpStatusException(HttpStatus.PRECONDITION_FAILED, "Order placement requires explicit confirmation"); normalized(request.items); orders.findByIdempotencyKey(request.idempotencyKey)?.let { return queries.response(it) }; return try { queries.response(writer.write(request)) } catch (error: io.micronaut.data.exceptions.DataAccessException) { orders.findByIdempotencyKey(request.idempotencyKey)?.let(queries::response) ?: throw error } }
}

@Controller("/api/orders") @ExecuteOn(TaskExecutors.BLOCKING) @Requires(property = "petstore.database.enabled", value = "true")
class OrderController(private val queries: OrderQueryService, private val placement: OrderPlacementService) {
    @Post("/quote") @Operation(summary = "Quote current database prices without reserving stock") fun quote(@Body @Valid request: QuoteRequest) = queries.quote(request.items)
    @Post @Status(HttpStatus.CREATED) @Operation(summary = "Atomically place a confirmed, idempotent order") fun place(@Body @Valid request: PlaceOrderRequest) = placement.place(request)
    @Get("/{orderNumber}") fun get(@PathVariable orderNumber: String) = queries.get(orderNumber)
}
