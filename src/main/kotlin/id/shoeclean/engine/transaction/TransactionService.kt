package id.shoeclean.engine.transaction

import id.shoeclean.engine.exceptions.DuplicateTransactionException
import id.shoeclean.engine.exceptions.InvalidOrderStatusException
import id.shoeclean.engine.exceptions.TransactionNotFoundException
import id.shoeclean.engine.orders.Order
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * The service class to handle business logic related to [Transaction].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-31
 */
@Service
class TransactionService(private val transactionRepository: TransactionRepository) {

    /**
     * a function to find all the [Transaction] of a specific account using some parameter to
     * filter the data.
     *
     * @param accountId the account unique identifier.
     * @param filter the parameter to filter the data using USC ID.
     * @param createdAtFrom the starts date to filter the data.
     * @param createdAtTo the ends date to filter the data.
     * @param pageable the [Pageable].
     * @return the [Page] of [Transaction].
     */
    fun findAll(
        accountId: Long,
        filter: String?,
        createdAtFrom: OffsetDateTime?,
        createdAtTo: OffsetDateTime?,
        pageable: Pageable
    ): Page<Transaction> {
        return transactionRepository.findAll(
            accountId,
            filter,
            createdAtFrom ?: OffsetDateTime.of(LocalDate.EPOCH, LocalTime.MIN, ZoneOffset.UTC),
            createdAtTo ?: OffsetDateTime.now(),
            pageable
        )
    }

    /**
     * a function to handle creating new [Transaction]. This function was used by the application event listener.
     *
     * @param request the [EventNewTransactionRequest].
     * @return the [Transaction] instance.
     */
    fun create(request: EventNewTransactionRequest): Transaction {
        val isDuplicate = isDuplicate(request.order)
        // -- check is the order duplicated --
        require(!isDuplicate) {
            throw DuplicateTransactionException("the order ${request.order.uscId} already created")
        }
        // -- determine the transaction status by the finalAmount --
        val status = if (request.finalAmount.compareTo(BigDecimal.ZERO) == 0) {
            TransactionStatus.PAID
        } else {
            TransactionStatus.UNPAID
        }
        // -- setup new transaction --
        val transaction = Transaction(
            request.order,
            request.totalAmount,
            request.deduction
        ).apply {
            this.method = request.method
            this.status = status
        }
        // -- save the instance --
        return transactionRepository.save(transaction)
    }

    /**
     * a function to find the [Transaction] of the given [Order].
     *
     * @param order the [Order] instance.
     * @return the [Transaction] or null when the order is not confirmed yet.
     */
    fun findByOrder(order: Order): Transaction? {
        return transactionRepository.findByOrder(order)
    }

    /**
     * a function to mark the [Transaction] of the given [Order] as paid. This is used for the manual payment
     * (e.g. Cash on Delivery) once the cash was collected by the courier.
     *
     * @param order the [Order] instance.
     * @return the updated [Transaction].
     */
    fun markAsPaid(order: Order): Transaction {
        val transaction = findByOrder(order)
            ?: throw TransactionNotFoundException("no transaction was found for order '${order.uscId}'")
        // -- a canceled transaction cannot be paid --
        if (transaction.status == TransactionStatus.CANCELED) {
            throw InvalidOrderStatusException("transaction of order '${order.uscId}' was canceled")
        }
        // -- nothing to do when the transaction is already paid --
        if (transaction.status == TransactionStatus.PAID) {
            return transaction
        }
        transaction.status = TransactionStatus.PAID
        return transactionRepository.save(transaction)
    }

    /**
     * a function to cancel the [Transaction] of the given [Order], if any.
     *
     * @param order the [Order] instance.
     */
    fun cancel(order: Order) {
        val transaction = findByOrder(order) ?: return
        transaction.status = TransactionStatus.CANCELED
        transactionRepository.save(transaction)
    }

    /**
     * a function to check is the given [Order] was created in transaction or not.
     *
     * @param order the [Order] instance.
     * @return the boolean to determine the [Transaction] was duplicated.
     */
    private fun isDuplicate(order: Order): Boolean {
        return transactionRepository.findByOrder(order) != null
    }
}
