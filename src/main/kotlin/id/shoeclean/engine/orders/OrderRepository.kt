package id.shoeclean.engine.orders

import id.shoeclean.engine.accounts.Account
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

/**
 * The interface represent the repository of [Order].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-26
 */
interface OrderRepository : JpaRepository<Order, Long> {

    /**
     * a method to find the [Order] by [Account] and order ID.
     *
     * @param uscId the Urban Sneaker Care order unique identifier.
     * @param account the [Order] instance.
     * @return the [Order] or null.
     */
    fun findByUscIdAndAccount(uscId: String, account: Account): Order?

    /**
     * a method to find all [Order] of an [Account].
     *
     * @param account the [Account] instance.
     * @param pageable the [Pageable].
     * @return the [Page] of [Order].
     */
    fun findAllByAccount(account: Account, pageable: Pageable): Page<Order>

    /**
     * a method to find all [Order] of an [Account] with a specific status.
     *
     * @param account the [Account] instance.
     * @param status the [OrderStatus].
     * @param pageable the [Pageable].
     * @return the [Page] of [Order].
     */
    fun findAllByAccountAndStatus(account: Account, status: OrderStatus, pageable: Pageable): Page<Order>

    /**
     * a method to find the [Order] by the order unique identifier, regardless of the owner. Used by backoffice.
     *
     * @param uscId the Urban Sneaker Care order unique identifier.
     * @return the [Order] or null.
     */
    fun findByUscId(uscId: String): Order?

    /**
     * a method to find all [Order] with a specific status. Used by backoffice.
     *
     * @param status the [OrderStatus].
     * @param pageable the [Pageable].
     * @return the [Page] of [Order].
     */
    fun findAllByStatus(status: OrderStatus, pageable: Pageable): Page<Order>
}
