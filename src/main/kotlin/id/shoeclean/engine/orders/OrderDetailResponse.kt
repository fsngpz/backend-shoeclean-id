package id.shoeclean.engine.orders

import id.shoeclean.engine.addresses.AddressResponse
import id.shoeclean.engine.catalogs.ServiceType
import id.shoeclean.engine.sneakers.SneakerResponse
import id.shoeclean.engine.transaction.TransactionMethod
import id.shoeclean.engine.transaction.TransactionStatus
import java.math.BigDecimal
import java.time.OffsetDateTime

/**
 * The data class represent the detail of [Order].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-30
 */
data class OrderDetailResponse(
    val uscId: String,
    val address: AddressResponse,
    val totalPairs: Int,
    val serviceType: ServiceType,
    val price: BigDecimal,
    val discount: BigDecimal,
    val deliveryFee: BigDecimal,
    val subtotal: BigDecimal, // Subtotal represent the price * total pairs
    val totalAmount: BigDecimal, // Total amount represent the subtotal + delivery fee - discount
    val status: OrderStatus? = null,
    val nextStatuses: List<OrderStatus> = emptyList(),
    val isCancelable: Boolean = false,
    val sneakers: List<SneakerResponse> = emptyList(),
    val voucherCode: String? = null,
    val paymentMethod: TransactionMethod? = null, // null until the order is confirmed
    val paymentStatus: TransactionStatus? = null, // null until the order is confirmed
    val createdAt: OffsetDateTime? = null,
    val updatedAt: OffsetDateTime? = null
)
