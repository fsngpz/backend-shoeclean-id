package id.shoeclean.engine.orders

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/**
 * The test class for [OrderStatus] transitions.
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class OrderStatusTest {

    @Test
    fun `happy path transitions are allowed`() {
        val path = listOf(
            OrderStatus.PENDING_CONFIRMATION,
            OrderStatus.PENDING,
            OrderStatus.ON_PICKUP,
            OrderStatus.CLEANING,
            OrderStatus.ON_DELIVERY,
            OrderStatus.DELIVERED
        )
        path.zipWithNext().forEach { (from, to) ->
            assertThat(from.canTransitionTo(to)).describedAs("$from -> $to").isTrue
        }
    }

    @Test
    fun `cannot skip steps or go backwards`() {
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.CLEANING)).isFalse
        assertThat(OrderStatus.CLEANING.canTransitionTo(OrderStatus.ON_PICKUP)).isFalse
        assertThat(OrderStatus.ON_DELIVERY.canTransitionTo(OrderStatus.PENDING)).isFalse
    }

    @Test
    fun `can be canceled only until picked up`() {
        assertThat(OrderStatus.PENDING_CONFIRMATION.canTransitionTo(OrderStatus.CANCELED)).isTrue
        assertThat(OrderStatus.PENDING.canTransitionTo(OrderStatus.CANCELED)).isTrue
        assertThat(OrderStatus.ON_PICKUP.canTransitionTo(OrderStatus.CANCELED)).isTrue
        assertThat(OrderStatus.CLEANING.canTransitionTo(OrderStatus.CANCELED)).isFalse
        assertThat(OrderStatus.ON_DELIVERY.canTransitionTo(OrderStatus.CANCELED)).isFalse
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus::class, names = ["DELIVERED", "CANCELED"])
    fun `terminal statuses have no next status`(status: OrderStatus) {
        assertThat(status.nextStatuses).isEmpty()
    }

    @Test
    fun `customer can cancel only before pickup`() {
        val cancelable = OrderStatus.entries.filter { it.isCancelableByCustomer }
        assertThat(cancelable).containsExactlyInAnyOrder(OrderStatus.PENDING_CONFIRMATION, OrderStatus.PENDING)
    }
}
