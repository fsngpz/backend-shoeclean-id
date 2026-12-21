package id.shoeclean.engine.orders

/**
 * The enum class represent the status of [Order].
 *
 * The happy path of an order is:
 * `PENDING_CONFIRMATION -> PENDING -> ON_PICKUP -> CLEANING -> ON_DELIVERY -> DELIVERED`.
 * An order can be canceled until the sneakers are picked up.
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-26
 */
enum class OrderStatus {
    PENDING, // Order created and confirmed by user, waiting for backoffice moving the status
    PENDING_CONFIRMATION, // Order created but not confirmed by user
    ON_PICKUP,
    ON_DELIVERY,
    CLEANING,
    DELIVERED,
    CANCELED;

    /**
     * the statuses that this status is allowed to move into.
     */
    val nextStatuses: Set<OrderStatus>
        get() = when (this) {
            PENDING_CONFIRMATION -> setOf(PENDING, CANCELED)
            PENDING -> setOf(ON_PICKUP, CANCELED)
            ON_PICKUP -> setOf(CLEANING, CANCELED)
            CLEANING -> setOf(ON_DELIVERY)
            ON_DELIVERY -> setOf(DELIVERED)
            DELIVERED, CANCELED -> emptySet()
        }

    /**
     * a function to check whether this status can move into the [target] status.
     *
     * @param target the desired [OrderStatus].
     * @return true when the transition is allowed.
     */
    fun canTransitionTo(target: OrderStatus): Boolean = target in nextStatuses

    /**
     * a flag to determine the order can still be canceled by the customer.
     */
    val isCancelableByCustomer: Boolean
        get() = this == PENDING_CONFIRMATION || this == PENDING
}
