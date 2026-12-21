package id.shoeclean.engine.transaction

import id.shoeclean.engine.exceptions.DuplicateTransactionException
import id.shoeclean.engine.exceptions.InvalidOrderStatusException
import id.shoeclean.engine.exceptions.TransactionNotFoundException
import id.shoeclean.engine.orders.Order
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import java.math.BigDecimal
import java.time.OffsetDateTime

/**
 * The test class of [TransactionService].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-31
 */
@SpringBootTest(classes = [TransactionService::class])
class TransactionServiceTest(@Autowired private val transactionService: TransactionService) {

    @MockBean
    private lateinit var mockTransactionRepository: TransactionRepository

    @Test
    fun `dependencies are not null`() {
        assertThat(transactionService).isNotNull
        assertThat(mockTransactionRepository).isNotNull
    }

    @Test
    fun `create success UNPAID status`() {
        val mockOrder = mock<Order>()
        val request = EventNewTransactionRequest(
            mockOrder,
            BigDecimal(10_000_000),
            BigDecimal.ZERO,
            BigDecimal(10_000_000),
            TransactionMethod.BANK_TRANSFER
        )
        val mockTransaction = mock<Transaction>()
        // -- mock --
        whenever(mockTransactionRepository.save(any<Transaction>())).thenReturn(mockTransaction)

        // -- execute --
        val result = transactionService.create(request)
        assertThat(result.javaClass).isEqualTo(Transaction::class.java)

        // -- verify --
        val captor = argumentCaptor<Transaction>()
        verify(mockTransactionRepository).save(captor.capture())
        val captured = captor.firstValue
        assertThat(captured).isNotNull
        assertThat(captured.status).isEqualTo(TransactionStatus.UNPAID)
    }

    @Test
    fun `create success PAID status`() {
        val mockOrder = mock<Order>()
        val request = EventNewTransactionRequest(
            mockOrder,
            BigDecimal(10_000_000),
            BigDecimal(10_000_000),
            BigDecimal.ZERO,
            TransactionMethod.BANK_TRANSFER
        )
        val mockTransaction = mock<Transaction>()
        // -- mock --
        whenever(mockTransactionRepository.save(any<Transaction>())).thenReturn(mockTransaction)

        // -- execute --
        val result = transactionService.create(request)
        assertThat(result.javaClass).isEqualTo(Transaction::class.java)

        // -- verify --
        val captor = argumentCaptor<Transaction>()
        verify(mockTransactionRepository).save(captor.capture())
        val captured = captor.firstValue
        assertThat(captured).isNotNull
        assertThat(captured.status).isEqualTo(TransactionStatus.PAID)
    }

    @Test
    fun `create, attempting to create duplicate order`() {
        val mockOrder = mock<Order>()
        val request = EventNewTransactionRequest(
            mockOrder,
            BigDecimal(10_000_000),
            BigDecimal.ZERO,
            BigDecimal(10_000_000),
            TransactionMethod.BANK_TRANSFER
        )
        val mockTransaction = mock<Transaction>()
        // -- mock --
        whenever(mockTransactionRepository.findByOrder(any<Order>())).thenReturn(mockTransaction)

        // -- execute --
        assertThrows<DuplicateTransactionException> { transactionService.create(request) }

        // -- verify --
        verify(mockTransactionRepository, never()).save(any<Transaction>())
    }

    @Test
    fun `findAll, return empty`() {
        // -- mock --
        whenever(
            mockTransactionRepository.findAll(
                any<Long>(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
                any<Pageable>()
            )
        ).thenReturn(Page.empty())

        // -- execute --
        val result = transactionService.findAll(1L, null, null, null, Pageable.unpaged())
        assertThat(result).isEmpty()

        // -- verify --
        val captorCreatedAtFrom = argumentCaptor<OffsetDateTime>()
        val captorCreatedAtTo = argumentCaptor<OffsetDateTime>()
        verify(mockTransactionRepository).findAll(
            any<Long>(),
            anyOrNull(),
            captorCreatedAtFrom.capture(),
            captorCreatedAtTo.capture(),
            any<Pageable>()
        )
        val capturedCreatedAtFrom = captorCreatedAtFrom.firstValue
        val capturedCreatedAtTo = captorCreatedAtTo.firstValue
        assertThat(capturedCreatedAtFrom).isNotNull
        assertThat(capturedCreatedAtTo).isNotNull
    }

    @Test
    fun `findAll, success with data`() {
        val mockTransactionOne = mock<Transaction>()
        val mockTransactionTwo = mock<Transaction>()
        val mockTransactionThree = mock<Transaction>()
        // -- mock --
        whenever(
            mockTransactionRepository.findAll(
                any<Long>(),
                anyOrNull(),
                anyOrNull(),
                anyOrNull(),
                any<Pageable>()
            )
        ).thenReturn(PageImpl(listOf(mockTransactionOne, mockTransactionTwo, mockTransactionThree)))

        // -- execute --
        val result = transactionService.findAll(1L, null, null, null, Pageable.unpaged())
        assertThat(result).isNotEmpty.hasSize(3)

        // -- verify --
        val captorCreatedAtFrom = argumentCaptor<OffsetDateTime>()
        val captorCreatedAtTo = argumentCaptor<OffsetDateTime>()
        verify(mockTransactionRepository).findAll(
            any<Long>(),
            anyOrNull(),
            captorCreatedAtFrom.capture(),
            captorCreatedAtTo.capture(),
            any<Pageable>()
        )
        val capturedCreatedAtFrom = captorCreatedAtFrom.firstValue
        val capturedCreatedAtTo = captorCreatedAtTo.firstValue
        assertThat(capturedCreatedAtFrom).isNotNull
        assertThat(capturedCreatedAtTo).isNotNull
    }

    @Test
    fun `findByOrder, delegates to repository`() {
        val mockOrder = mock<Order>()
        val mockTransaction = mock<Transaction>()
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(mockTransaction)

        assertThat(transactionService.findByOrder(mockOrder)).isSameAs(mockTransaction)
    }

    @Test
    fun `cancel, sets the transaction status to CANCELED`() {
        val mockOrder = mock<Order>()
        val transaction = Transaction(mockOrder, BigDecimal(10_000), BigDecimal.ZERO)
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(transaction)

        transactionService.cancel(mockOrder)

        assertThat(transaction.status).isEqualTo(TransactionStatus.CANCELED)
        verify(mockTransactionRepository).save(transaction)
    }

    @Test
    fun `cancel, does nothing when the order has no transaction`() {
        val mockOrder = mock<Order>()
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(null)

        transactionService.cancel(mockOrder)

        verify(mockTransactionRepository, never()).save(any<Transaction>())
    }

    @Test
    fun `create, final amount zero with decimal scale is PAID`() {
        val request = EventNewTransactionRequest(
            mock<Order>(),
            BigDecimal(10_000),
            BigDecimal(10_000),
            BigDecimal("0.00"),
            TransactionMethod.CASH_ON_DELIVERY
        )
        whenever(mockTransactionRepository.save(any<Transaction>())).thenAnswer { it.getArgument<Transaction>(0) }

        val result = transactionService.create(request)

        assertThat(result.status).isEqualTo(TransactionStatus.PAID)
    }

    @Test
    fun `markAsPaid, sets UNPAID transaction to PAID`() {
        val mockOrder = mock<Order>()
        val transaction = Transaction(mockOrder, BigDecimal(10_000), BigDecimal.ZERO)
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(transaction)
        whenever(mockTransactionRepository.save(any<Transaction>())).thenAnswer { it.getArgument<Transaction>(0) }

        val result = transactionService.markAsPaid(mockOrder)

        assertThat(result.status).isEqualTo(TransactionStatus.PAID)
        verify(mockTransactionRepository).save(transaction)
    }

    @Test
    fun `markAsPaid, already paid is idempotent`() {
        val mockOrder = mock<Order>()
        val transaction = Transaction(mockOrder, BigDecimal(10_000), BigDecimal.ZERO).apply {
            this.status = TransactionStatus.PAID
        }
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(transaction)

        transactionService.markAsPaid(mockOrder)

        verify(mockTransactionRepository, never()).save(any<Transaction>())
    }

    @Test
    fun `markAsPaid, canceled transaction cannot be paid`() {
        val mockOrder = mock<Order>()
        val transaction = Transaction(mockOrder, BigDecimal(10_000), BigDecimal.ZERO).apply {
            this.status = TransactionStatus.CANCELED
        }
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(transaction)

        assertThrows<InvalidOrderStatusException> { transactionService.markAsPaid(mockOrder) }
    }

    @Test
    fun `markAsPaid, no transaction`() {
        val mockOrder = mock<Order>()
        whenever(mockTransactionRepository.findByOrder(mockOrder)).thenReturn(null)

        assertThrows<TransactionNotFoundException> { transactionService.markAsPaid(mockOrder) }
    }
}
