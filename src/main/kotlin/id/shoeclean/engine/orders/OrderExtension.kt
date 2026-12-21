package id.shoeclean.engine.orders

import id.shoeclean.engine.addresses.toResponse
import id.shoeclean.engine.sneakers.toResponse
import id.shoeclean.engine.transaction.Transaction
import id.shoeclean.engine.vouchers.AmountType
import id.shoeclean.engine.vouchers.Voucher
import id.shoeclean.engine.vouchers.VoucherType
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * an extension function to convert the [Order] to [SubmitOrderResponse].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-30
 */
fun Order.toSubmitOrderResponse(): SubmitOrderResponse {
    val uscId = this.uscId
    // -- validate the field orderId --
    requireNotNull(uscId) { "USC ID must not be null" }
    // -- return the instance --
    return SubmitOrderResponse(uscId)
}

/**
 * an extension function to convert the [Order] to [OrderDetailResponse]. This function also will calculate
 * the voucher of given [Order] instance.
 *
 * @return the [OrderDetailResponse].
 */
fun Order.toOrderDetailResponse(voucher: Voucher?, transaction: Transaction? = null): OrderDetailResponse {
    val uscId = this.uscId
    // -- validate the field orderId --
    requireNotNull(uscId) { "USC ID must not be null" }

    val totalPairs = this.totalPairs
    val price = this.catalog.price

    val discount = this.getDiscount(voucher)
    // get the subtotal from price * totalPairs
    val subtotal = price.multiply(BigDecimal(totalPairs))
    // get the totalAmount from subtotal - discount
    val totalAmount = subtotal.subtract(discount)

    return OrderDetailResponse(
        uscId = uscId,
        address = this.address.toResponse(),
        totalPairs = totalPairs,
        serviceType = this.catalog.serviceType,
        price = price,
        discount = discount,
        deliveryFee = BigDecimal.ZERO, // TODO: now the delivery hardcoded to be ZERO
        subtotal = subtotal,
        totalAmount = totalAmount,
        status = this.status,
        nextStatuses = this.status.nextStatuses.toList(),
        isCancelable = this.status.isCancelableByCustomer,
        sneakers = this.orderSneakers.map { it.sneaker.toResponse() },
        voucherCode = voucher?.code,
        paymentMethod = transaction?.method,
        paymentStatus = transaction?.status,
        createdAt = this.createdAt,
        updatedAt = this.updatedAt
    )
}

/**
 * an extension function to convert the [Order] to [OrderSummaryResponse].
 *
 * @param transaction the [Transaction] of the order, null when the order is not confirmed yet.
 * @return the [OrderSummaryResponse].
 */
fun Order.toOrderSummaryResponse(transaction: Transaction?): OrderSummaryResponse {
    val uscId = this.uscId
    // -- validate the field orderId --
    requireNotNull(uscId) { "USC ID must not be null" }
    val details = this.toOrderDetailResponse(this.voucher, transaction)
    return OrderSummaryResponse(
        uscId = uscId,
        serviceType = this.catalog.serviceType,
        totalPairs = this.totalPairs,
        status = this.status,
        totalAmount = details.totalAmount,
        paymentMethod = transaction?.method,
        paymentStatus = transaction?.status,
        createdAt = this.createdAt,
        updatedAt = this.updatedAt
    )
}

/**
 * a function to get the discount from [Order] instance. Basically this function will try to calculate the discount
 * based on voucher type.
 *
 * @return the [BigDecimal].
 */
fun Order.getDiscount(voucher: Voucher?): BigDecimal {
    val price = this.catalog.price
    val totalPairs = BigDecimal(this.totalPairs)
    requireNotNull(voucher) {
        return BigDecimal.ZERO
    }
    return if (voucher.type == VoucherType.FREE_PAIR) {
        var freePairs = voucher.amount
        // -- when the freePairs is greater than the totalPairs, return the totalPairs --
        if (freePairs > totalPairs) {
            freePairs = totalPairs
        }
        // -- for free pair it will calculate the price with the voucher amount --
        price.multiply(freePairs)
    } else {
        val subtotal = price.multiply(totalPairs)
        // -- a PERCENTAGE voucher takes a portion of the subtotal, otherwise it is a flat amount --
        var discount = if (voucher.amountType == AmountType.PERCENTAGE) {
            subtotal.multiply(voucher.amount).divide(BigDecimal(100), 0, RoundingMode.HALF_UP)
        } else {
            voucher.amount
        }
        // -- when the discount is greater than the subtotal, return the subtotal --
        if (discount > subtotal) {
            discount = subtotal
        }
        discount
    }
}
