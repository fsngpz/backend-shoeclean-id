package id.shoeclean.engine.orders

import id.shoeclean.engine.catalogs.ServiceType
import id.shoeclean.engine.transaction.TransactionMethod
import id.shoeclean.engine.transaction.TransactionStatus
import java.math.BigDecimal
import java.time.OffsetDateTime

/**
 * The data class represent a row in the list of [Order], used to track the orders.
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
data class OrderSummaryResponse(
    val uscId: String,
    val serviceType: ServiceType,
    val totalPairs: Int,
    val status: OrderStatus,
    val totalAmount: BigDecimal,
    val paymentMethod: TransactionMethod?,
    val paymentStatus: TransactionStatus?,
    val createdAt: OffsetDateTime,
    val updatedAt: OffsetDateTime?
)
