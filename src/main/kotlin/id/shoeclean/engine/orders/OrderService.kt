package id.shoeclean.engine.orders

import id.shoeclean.engine.accounts.AccountService
import id.shoeclean.engine.addresses.AddressService
import id.shoeclean.engine.catalogs.CatalogService
import id.shoeclean.engine.catalogs.ServiceType
import id.shoeclean.engine.exceptions.InvalidOrderStatusException
import id.shoeclean.engine.exceptions.OrderNotFoundException
import id.shoeclean.engine.transaction.EventNewTransactionRequest
import id.shoeclean.engine.transaction.TransactionMethod
import id.shoeclean.engine.transaction.TransactionService
import id.shoeclean.engine.vouchers.Voucher
import id.shoeclean.engine.vouchers.VoucherService
import jakarta.transaction.Transactional
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

/**
 * The service class to handle feature related to [Order].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-26
 */
@Service
class OrderService(
    private val accountService: AccountService,
    private val addressService: AddressService,
    private val catalogService: CatalogService,
    private val voucherService: VoucherService,
    private val orderSneakerService: OrderSneakerService,
    private val orderEventPublisher: OrderEventPublisher,
    private val orderRepository: OrderRepository,
    private val transactionService: TransactionService
) {
    /**
     * a function to find the [Order] of a specific account and specific order unique identifier.
     *
     * @param accountId the account unique identifier.
     * @param uscId the urban sneaker care order unique identifier.
     * @return the [Order] instance.
     */
    fun get(accountId: Long, uscId: String): Order {
        val account = accountService.get(accountId)
        // -- find the sneaker or else throw an exception --
        return orderRepository.findByUscIdAndAccount(uscId, account)
            ?: throw OrderNotFoundException("you dont have order with id '$uscId'")
    }

    /**
     * a function to find the [Order] by the order unique identifier regardless of the owner. Used by backoffice.
     *
     * @param uscId the urban sneaker care order unique identifier.
     * @return the [Order] instance.
     */
    fun getByUscId(uscId: String): Order {
        return orderRepository.findByUscId(uscId)
            ?: throw OrderNotFoundException("no order was found with id '$uscId'")
    }

    /**
     * a function to retrieve the [OrderDetailResponse] regardless of the owner. Used by backoffice.
     *
     * @param uscId the order unique identifier.
     * @return the [OrderDetailResponse].
     */
    fun getDetails(uscId: String): OrderDetailResponse {
        return getByUscId(uscId).toDetails()
    }

    /**
     * a function to find all [Order] of all accounts. Used by backoffice.
     *
     * @param status the optional [OrderStatus] to filter the orders.
     * @param pageable the [Pageable].
     * @return the [Page] of [OrderSummaryResponse].
     */
    fun findAll(status: OrderStatus?, pageable: Pageable): Page<OrderSummaryResponse> {
        val orders = if (status == null) {
            orderRepository.findAll(pageable)
        } else {
            orderRepository.findAllByStatus(status, pageable)
        }
        return orders.map { it.toOrderSummaryResponse(transactionService.findByOrder(it)) }
    }

    /**
     * a function to retrieve the [OrderDetailResponse].
     *
     * @param accountId the account unique identifier.
     * @param uscId the order unique identifier.
     * @return the [OrderDetailResponse].
     */
    fun getDetails(accountId: Long, uscId: String): OrderDetailResponse {
        val order = get(accountId, uscId)
        // -- map and return the details of Order --
        return order.toDetails()
    }

    /**
     * a function to find all [Order] of an account, newest first. This is the base of the order tracking feature.
     *
     * @param accountId the account unique identifier.
     * @param status the optional [OrderStatus] to filter the orders.
     * @param pageable the [Pageable].
     * @return the [Page] of [OrderSummaryResponse].
     */
    fun findAll(accountId: Long, status: OrderStatus?, pageable: Pageable): Page<OrderSummaryResponse> {
        val account = accountService.get(accountId)
        val orders = if (status == null) {
            orderRepository.findAllByAccount(account, pageable)
        } else {
            orderRepository.findAllByAccountAndStatus(account, status, pageable)
        }
        return orders.map { it.toOrderSummaryResponse(transactionService.findByOrder(it)) }
    }

    /**
     * a function to get the [OrderDetailResponse] of a specific [Order] with given voucher code.
     *
     * @param accountId the account unique identifier.
     * @param uscId the urban sneaker care unique identifier.
     * @param voucherCode the code of [Voucher].
     * @return the [OrderDetailResponse] instance.
     */
    fun applyVoucher(accountId: Long, uscId: String, voucherCode: String): OrderDetailResponse {
        val order = get(accountId, uscId)
        // -- get the voucher --
        val voucher = voucherService.get(voucherCode)
        // -- map and return the details of Order with Voucher --
        return order.toOrderDetailResponse(voucher)
    }

    /**
     * a method to handle request create new [Order].
     *
     * @param accountId the account unique identifier.
     * @param addressId the address unique identifier.
     * @param sneakerIds the list of sneaker unique identifier.
     * @param serviceType the [ServiceType].
     * @param totalPairs the total pairs of sneaker.
     * @return the [SubmitOrderResponse].
     */
    @Transactional
    fun create(
        accountId: Long,
        addressId: Long,
        sneakerIds: List<Long>,
        serviceType: ServiceType,
        totalPairs: Int
    ): SubmitOrderResponse {
        // -- validate the request --
        require(totalPairs in 1..MAX_PAIRS_PER_ORDER) {
            "field totalPairs must be between 1 and $MAX_PAIRS_PER_ORDER"
        }
        require(sneakerIds.size <= totalPairs) {
            "the number of sneakers cannot be greater than totalPairs"
        }
        // -- get the account using given id --
        val account = accountService.get(accountId)
        // -- get the address using given id --
        val address = addressService.get(accountId, addressId)
        // -- get the catalog by service type --
        val catalog = catalogService.getByServiceType(serviceType)
        // -- setup new Order instance --
        val order = Order(account, address, catalog, OrderStatus.PENDING_CONFIRMATION, totalPairs)
        // -- save the instance order --
        orderRepository.save(order)
        // -- create the OrderSneaker --
        orderSneakerService.createBulk(accountId, order, sneakerIds.distinct())
        // -- map then return the instance --
        return order.toSubmitOrderResponse()
    }

    /**
     * a function to handle confirm the [Order]. This function will set the voucher if any, move the order to
     * [OrderStatus.PENDING] and will send the event to create new transaction. An order can only be confirmed once.
     *
     * @param accountId the account unique identifier.
     * @param uscId the urban sole care unique identifier.
     * @param transactionMethod the [TransactionMethod].
     * @param voucherCode the voucher code.
     */
    @Transactional
    fun confirm(accountId: Long, uscId: String, transactionMethod: TransactionMethod, voucherCode: String?) {
        val order = get(accountId, uscId)
        // -- an order can only be confirmed once --
        if (order.status != OrderStatus.PENDING_CONFIRMATION) {
            throw InvalidOrderStatusException("order '$uscId' cannot be confirmed because it is ${order.status}")
        }
        // -- setup the variable to store voucher instance --
        var voucher: Voucher? = null
        // -- execute this block when voucherCode is not blank --
        if (!voucherCode.isNullOrBlank()) {
            // -- get the voucher and consume one of its quota --
            voucher = voucherService.get(voucherCode)
            voucherService.consume(voucher)
        }
        // -- set the voucher and the status to order instance --
        order.apply {
            this.voucher = voucher
            this.status = OrderStatus.PENDING
        }
        // -- save the order instance --
        orderRepository.save(order)
        // -- publish the event order to create new transaction --
        publish(order, voucher, transactionMethod)
    }

    /**
     * a function to let the customer cancel their own [Order]. Only allowed before the sneakers are picked up.
     *
     * @param accountId the account unique identifier.
     * @param uscId the urban sole care unique identifier.
     * @return the updated [OrderDetailResponse].
     */
    @Transactional
    fun cancel(accountId: Long, uscId: String): OrderDetailResponse {
        val order = get(accountId, uscId)
        if (!order.status.isCancelableByCustomer) {
            throw InvalidOrderStatusException("order '$uscId' cannot be canceled because it is ${order.status}")
        }
        return order.moveTo(OrderStatus.CANCELED).toDetails()
    }

    /**
     * a function to update the status of an [Order]. Used by backoffice to move the order along the lifecycle.
     *
     * @param uscId the urban sole care unique identifier.
     * @param status the target [OrderStatus].
     * @return the updated [OrderDetailResponse].
     */
    @Transactional
    fun updateStatus(uscId: String, status: OrderStatus): OrderDetailResponse {
        val order = getByUscId(uscId)
        // -- confirming an order creates the transaction, so it must be done by the customer --
        if (order.status == OrderStatus.PENDING_CONFIRMATION && status == OrderStatus.PENDING) {
            throw InvalidOrderStatusException("order '$uscId' must be confirmed by the customer")
        }
        if (!order.status.canTransitionTo(status)) {
            throw InvalidOrderStatusException(
                "order '$uscId' cannot move from ${order.status} to $status, allowed: ${order.status.nextStatuses}"
            )
        }
        return order.moveTo(status).toDetails()
    }

    /**
     * a function to mark the payment of an [Order] as paid, e.g. after the courier collected the cash
     * (Cash on Delivery). Used by backoffice.
     *
     * @param uscId the urban sole care unique identifier.
     * @return the updated [OrderDetailResponse].
     */
    @Transactional
    fun markAsPaid(uscId: String): OrderDetailResponse {
        val order = getByUscId(uscId)
        if (order.status == OrderStatus.CANCELED || order.status == OrderStatus.PENDING_CONFIRMATION) {
            throw InvalidOrderStatusException("order '$uscId' cannot be paid because it is ${order.status}")
        }
        val transaction = transactionService.markAsPaid(order)
        return order.toOrderDetailResponse(order.voucher, transaction)
    }

    /**
     * a private function to move the [Order] into the given status and apply the side effects.
     *
     * @param status the target [OrderStatus].
     * @return the saved [Order].
     */
    private fun Order.moveTo(status: OrderStatus): Order {
        this.status = status
        val saved: Order? = orderRepository.save(this)
        // -- when canceled, cancel the transaction and give back the voucher quota --
        if (status == OrderStatus.CANCELED) {
            transactionService.cancel(this)
            this.voucher?.let { voucherService.release(it) }
        }
        return saved ?: this
    }

    /**
     * a private function to map the [Order] to [OrderDetailResponse] including the payment information.
     *
     * @return the [OrderDetailResponse].
     */
    private fun Order.toDetails(): OrderDetailResponse {
        // -- validate the uscId first so an incomplete order fails fast --
        requireNotNull(this.uscId) { "USC ID must not be null" }
        return this.toOrderDetailResponse(this.voucher, transactionService.findByOrder(this))
    }

    /**
     * a private function to publish the [Order] to create new transaction.
     *
     * @param order the [Order] instance.
     * @param voucher the [Voucher] instance.
     * @param transactionMethod the [TransactionMethod].
     */
    private fun publish(order: Order, voucher: Voucher?, transactionMethod: TransactionMethod) {
        val orderDetails = order.toOrderDetailResponse(voucher)
        // -- setup new event request --
        val request = EventNewTransactionRequest(
            order,
            orderDetails.subtotal,
            orderDetails.discount,
            orderDetails.totalAmount,
            transactionMethod,
        )
        // -- publish the event --
        orderEventPublisher.publish(request)
    }

    companion object {
        const val MAX_PAIRS_PER_ORDER = 50
    }
}
