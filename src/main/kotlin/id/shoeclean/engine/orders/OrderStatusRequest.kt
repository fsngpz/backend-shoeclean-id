package id.shoeclean.engine.orders

/**
 * The request class to update the status of [Order] from backoffice.
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
data class OrderStatusRequest(val status: OrderStatus?)
