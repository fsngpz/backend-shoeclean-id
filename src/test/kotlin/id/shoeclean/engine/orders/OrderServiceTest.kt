package id.shoeclean.engine.orders

import id.shoeclean.engine.accounts.Account
import id.shoeclean.engine.accounts.AccountService
import id.shoeclean.engine.addresses.Address
import id.shoeclean.engine.addresses.AddressService
import id.shoeclean.engine.catalogs.Catalog
import id.shoeclean.engine.catalogs.CatalogService
import id.shoeclean.engine.catalogs.ServiceType
import id.shoeclean.engine.exceptions.InvalidOrderStatusException
import id.shoeclean.engine.exceptions.OrderNotFoundException
import id.shoeclean.engine.sneakers.Sneaker
import id.shoeclean.engine.transaction.EventNewTransactionRequest
import id.shoeclean.engine.transaction.Transaction
import id.shoeclean.engine.transaction.TransactionMethod
import id.shoeclean.engine.transaction.TransactionService
import id.shoeclean.engine.transaction.TransactionStatus
import id.shoeclean.engine.vouchers.AmountType
import id.shoeclean.engine.vouchers.Voucher
import id.shoeclean.engine.vouchers.VoucherService
import id.shoeclean.engine.vouchers.VoucherType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.math.BigDecimal
import java.time.OffsetDateTime
import kotlin.random.Random

/**
 * The test class for [OrderService].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-30
 */
@SpringBootTest(classes = [OrderService::class])
class OrderServiceTest(@Autowired private val orderService: OrderService) {
    @MockBean
    private lateinit var mockAccountService: AccountService

    @MockBean
    private lateinit var mockAddressService: AddressService

    @MockBean
    private lateinit var mockCatalogService: CatalogService

    @MockBean
    private lateinit var mockOrderSneakerService: OrderSneakerService

    @MockBean
    private lateinit var mockVoucherService: VoucherService

    @MockBean
    private lateinit var mockOrderRepository: OrderRepository

    @MockBean
    private lateinit var mockOrderEventPublisher: OrderEventPublisher

    @MockBean
    private lateinit var mockTransactionService: TransactionService

    @Test
    fun `dependencies are not null`() {
        assertThat(orderService).isNotNull
        assertThat(mockAccountService).isNotNull
        assertThat(mockAddressService).isNotNull
        assertThat(mockCatalogService).isNotNull
        assertThat(mockOrderSneakerService).isNotNull
        assertThat(mockOrderRepository).isNotNull
        assertThat(mockOrderEventPublisher).isNotNull
    }

    @Test
    fun `create, success`() {
        val mockAccount = mock<Account>()
        val mockAddress = mock<Address>()
        val mockCatalog = mock<Catalog>()
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockAddressService.get(any<Long>(), any<Long>())).thenReturn(mockAddress)
        whenever(mockCatalogService.getByServiceType(any<ServiceType>())).thenReturn(mockCatalog)
        whenever(mockOrderRepository.save(any<Order>())).thenAnswer { invocation ->
            val order = invocation.getArgument<Order>(0)
            order.uscId = "USCID-1021213"
            order
        }

        // -- execute --
        assertAll({ orderService.create(1L, 1L, listOf(1L, 2L), ServiceType.REPAIR, 2) })

        // -- verify --
        verify(mockOrderSneakerService).createBulk(any<Long>(), any<Order>(), any<List<Long>>())

        // -- captor --
        val captor = argumentCaptor<Order>()
        verify(mockOrderRepository).save(captor.capture())
        val captured = captor.firstValue
        assertThat(captured.status).isEqualTo(OrderStatus.PENDING_CONFIRMATION)
    }

    @Test
    fun `create, order id is null`() {
        val mockAccount = mock<Account>()
        val mockAddress = mock<Address>()
        val mockCatalog = mock<Catalog>()
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockAddressService.get(any<Long>(), any<Long>())).thenReturn(mockAddress)
        whenever(mockCatalogService.getByServiceType(any<ServiceType>())).thenReturn(mockCatalog)
        whenever(mockOrderRepository.save(any<Order>())).thenAnswer { invocation ->
            val order = invocation.getArgument<Order>(0)
            order.uscId = null
            order
        }

        // -- execute --
        assertThrows<IllegalArgumentException> {
            orderService.create(
                1L,
                1L,
                listOf(1L, 2L),
                ServiceType.REPAIR,
                2
            )
        }

        // -- verify --
        verify(mockOrderSneakerService).createBulk(any<Long>(), any<Order>(), any<List<Long>>())

        // -- captor --
        val captor = argumentCaptor<Order>()
        verify(mockOrderRepository).save(captor.capture())
        val captured = captor.firstValue
        assertThat(captured.status).isEqualTo(OrderStatus.PENDING_CONFIRMATION)
    }

    @Test
    fun `get, not found`() {
        val mockAccount = mock<Account>()
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(null)

        // -- execute --
        assertThrows<OrderNotFoundException> { orderService.get(1L, "USC111") }

        // -- verify --
        verify(mockAccountService).get(any<Long>())
    }

    @Test
    fun `get, success`() {
        val mockOrder = mock<Order>()
        val mockAccount = mock<Account>()
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.get(1L, "USC111")
        assertThat(result.javaClass).isEqualTo(Order::class.java)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
    }

    @Test
    fun `getDetails, order id null`() {
        val mockOrder = mock<Order>()
        val mockAccount = mock<Account>()
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        assertThrows<IllegalArgumentException> { orderService.getDetails(1L, "USC111") }

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    /**
     * This test will return zero of the total amount because the total pairs of order is 2 while the voucher amount
     * is 3 with type [VoucherType.FREE_PAIR].
     *
     */
    @Test
    fun `getDetails, total pairs not suffice the voucher amount`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.REPAIR, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.FREE_PAIR,
            AmountType.AMOUNT,
            BigDecimal(3),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
            this.voucher = mockVoucher
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.totalAmount).isZero

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    /**
     * This test will return the total amount to 30_000 because the subtotal of order is 30_000 while the voucher a
     * mount is 50_000 with type [VoucherType.DISCOUNT].
     *
     */
    @Test
    fun `getDetails, voucher amount greater than subtotal`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.REPAIR, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.DISCOUNT,
            AmountType.AMOUNT,
            BigDecimal(50_000),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
            this.voucher = mockVoucher
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- set the expected discount which is TotalPairs * Price --
        val expectedDiscount = BigDecimal(mockOrder.totalPairs).multiply(mockCatalog.price)
        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.discount).isEqualTo(expectedDiscount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    @Test
    fun `getDetails, with free pair voucher`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.FREE_PAIR,
            AmountType.AMOUNT,
            BigDecimal(1),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
            this.voucher = mockVoucher
        }

        val expectedPrice = mockCatalog.price
        val expectedDiscount = mockCatalog.price.multiply(mockVoucher.amount)
        val expectedSubtotal = mockCatalog.price.multiply(BigDecimal(mockOrder.totalPairs))
        val expectedTotalAmount = expectedSubtotal.subtract(expectedDiscount)
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.uscId).isEqualTo(mockOrder.uscId)
        assertThat(result.totalPairs).isEqualTo(mockOrder.totalPairs)
        assertThat(result.serviceType).isEqualTo(mockCatalog.serviceType)
        assertThat(result.price).isEqualTo(expectedPrice)
        assertThat(result.discount).isEqualTo(expectedDiscount)
        assertThat(result.subtotal).isEqualTo(expectedSubtotal)
        assertThat(result.totalAmount).isEqualTo(expectedTotalAmount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    @Test
    fun `getDetails, with discount voucher`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.DISCOUNT,
            AmountType.AMOUNT,
            BigDecimal(10_000),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
            this.voucher = mockVoucher
        }

        val expectedPrice = mockCatalog.price
        val expectedDiscount = mockVoucher.amount
        val expectedSubtotal = mockCatalog.price.multiply(BigDecimal(mockOrder.totalPairs))
        val expectedTotalAmount = expectedSubtotal.subtract(expectedDiscount)
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.uscId).isEqualTo(mockOrder.uscId)
        assertThat(result.totalPairs).isEqualTo(mockOrder.totalPairs)
        assertThat(result.serviceType).isEqualTo(mockCatalog.serviceType)
        assertThat(result.price).isEqualTo(expectedPrice)
        assertThat(result.discount).isEqualTo(expectedDiscount)
        assertThat(result.subtotal).isEqualTo(expectedSubtotal)
        assertThat(result.totalAmount).isEqualTo(expectedTotalAmount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    @Test
    fun `getDetails, without voucher`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
        }

        val expectedPrice = mockCatalog.price
        val expectedDiscount = BigDecimal.ZERO
        val expectedSubtotal = mockCatalog.price.multiply(BigDecimal(mockOrder.totalPairs))
        val expectedTotalAmount = expectedSubtotal.subtract(expectedDiscount)
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.uscId).isEqualTo(mockOrder.uscId)
        assertThat(result.totalPairs).isEqualTo(mockOrder.totalPairs)
        assertThat(result.serviceType).isEqualTo(mockCatalog.serviceType)
        assertThat(result.price).isEqualTo(expectedPrice)
        assertThat(result.discount).isEqualTo(expectedDiscount)
        assertThat(result.subtotal).isEqualTo(expectedSubtotal)
        assertThat(result.totalAmount).isEqualTo(expectedTotalAmount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    /**
     * This test will return total amount ZERO because the total pairs of order is 2 while the voucher amount is 3 with
     * type [VoucherType.FREE_PAIR].
     *
     */
    @Test
    fun `applyVoucher, voucher free pairs greater than total pairs`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.REPAIR, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.FREE_PAIR,
            AmountType.AMOUNT,
            BigDecimal(3),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)
        whenever(mockVoucherService.get(any<String>())).thenReturn(mockVoucher)

        // -- execute --
        val result = orderService.applyVoucher(
            1L,
            "USC111",
            "USCXUnitTest"
        )
        assertThat(result.totalAmount).isZero

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    /**
     * This test will return the discount 30_000 because the subtotal of order is 30_000 while the voucher amount
     * is 50_000 with type [VoucherType.DISCOUNT].
     *
     */
    @Test
    fun `applyVoucher, voucher amount greater than subtotal`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.REPAIR, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.DISCOUNT,
            AmountType.AMOUNT,
            BigDecimal(50_000),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)
        whenever(mockVoucherService.get(any<String>())).thenReturn(mockVoucher)

        val expectedDiscount = BigDecimal(mockOrder.totalPairs).multiply(mockCatalog.price)
        // -- execute --
        val result = orderService.applyVoucher(
            1L,
            "USC111",
            "USCXUnitTest"
        )
        assertThat(result.discount).isEqualTo(expectedDiscount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    @Test
    fun `applyVoucher, with free pair voucher`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.FREE_PAIR,
            AmountType.AMOUNT,
            BigDecimal(1),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
        }

        val expectedPrice = mockCatalog.price
        val expectedDiscount = mockCatalog.price.multiply(mockVoucher.amount)
        val expectedSubtotal = mockCatalog.price.multiply(BigDecimal(mockOrder.totalPairs))
        val expectedTotalAmount = expectedSubtotal.subtract(expectedDiscount)
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)
        whenever(mockVoucherService.get(any<String>())).thenReturn(mockVoucher)

        // -- execute --
        val result = orderService.applyVoucher(
            1L,
            "USC111",
            "USCXUnitTest"
        )
        assertThat(result.uscId).isEqualTo(mockOrder.uscId)
        assertThat(result.totalPairs).isEqualTo(mockOrder.totalPairs)
        assertThat(result.serviceType).isEqualTo(mockCatalog.serviceType)
        assertThat(result.price).isEqualTo(expectedPrice)
        assertThat(result.discount).isEqualTo(expectedDiscount)
        assertThat(result.subtotal).isEqualTo(expectedSubtotal)
        assertThat(result.totalAmount).isEqualTo(expectedTotalAmount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    @Test
    fun `applyVoucher, with discount voucher`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.DISCOUNT,
            AmountType.AMOUNT,
            BigDecimal(10_000),
            OffsetDateTime.now()
        )

        val mockOrder = Order(
            mockAccount,
            mockAddress,
            mockCatalog,
            OrderStatus.PENDING_CONFIRMATION,
            2
        ).apply {
            this.uscId = "USC111"
        }

        val expectedPrice = mockCatalog.price
        val expectedDiscount = mockVoucher.amount
        val expectedSubtotal = mockCatalog.price.multiply(BigDecimal(mockOrder.totalPairs))
        val expectedTotalAmount = expectedSubtotal.subtract(expectedDiscount)
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)
        whenever(mockVoucherService.get(any<String>())).thenReturn(mockVoucher)

        // -- execute --
        val result = orderService.applyVoucher(
            1L,
            "USC111",
            "USCXUnitTest"
        )
        assertThat(result.uscId).isEqualTo(mockOrder.uscId)
        assertThat(result.totalPairs).isEqualTo(mockOrder.totalPairs)
        assertThat(result.serviceType).isEqualTo(mockCatalog.serviceType)
        assertThat(result.price).isEqualTo(expectedPrice)
        assertThat(result.discount).isEqualTo(expectedDiscount)
        assertThat(result.subtotal).isEqualTo(expectedSubtotal)
        assertThat(result.totalAmount).isEqualTo(expectedTotalAmount)

        // -- verify --
        verify(mockAccountService).get(any<Long>())
        verify(mockOrderRepository).findByUscIdAndAccount(any<String>(), any<Account>())
    }

    @Test
    fun `confirm, success WITHOUT voucher code`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockOrder = Order(mockAccount, mockAddress, mockCatalog, OrderStatus.PENDING_CONFIRMATION, 1).apply {
            this.id = 1
            this.uscId = "USC111"
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        assertAll({
            orderService.confirm(
                1L,
                "USCID11",
                TransactionMethod.CASH_ON_DELIVERY,
                null
            )
        })

        // -- verify --
        verify(mockVoucherService, never()).get(any<String>())
        verify(mockOrderRepository).save(any<Order>())
        verify(mockOrderEventPublisher).publish(any<EventNewTransactionRequest>())
    }

    @Test
    fun `confirm, success WITH voucher code`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockOrder = Order(mockAccount, mockAddress, mockCatalog, OrderStatus.PENDING_CONFIRMATION, 2).apply {
            this.id = 1
            this.uscId = "USC111"
        }
        val mockVoucher = Voucher(
            "TEST",
            VoucherType.FREE_PAIR,
            AmountType.AMOUNT,
            BigDecimal(1),
            OffsetDateTime.now()
        )
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockVoucherService.get(any<String>())).thenReturn(mockVoucher)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        assertAll({
            orderService.confirm(
                1L,
                "USCID11",
                TransactionMethod.CASH_ON_DELIVERY,
                "VOUCHX1"
            )
        })

        // -- verify --
        verify(mockVoucherService).get(any<String>())
        verify(mockOrderRepository).save(any<Order>())
        verify(mockOrderEventPublisher).publish(any<EventNewTransactionRequest>())
    }

    /**
     * A 10% PERCENTAGE voucher on 2 pairs of 15_000 (subtotal 30_000) must give 3_000 discount,
     * not a flat 10 rupiah.
     */
    @Test
    fun `getDetails, with percentage discount voucher`() {
        val mockAccount = mock<Account>()
        val mockAddress = createMockAddress()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TENPERCENT",
            VoucherType.DISCOUNT,
            AmountType.PERCENTAGE,
            BigDecimal(10),
            OffsetDateTime.now().plusDays(1)
        )
        val mockOrder = Order(mockAccount, mockAddress, mockCatalog, OrderStatus.PENDING_CONFIRMATION, 2).apply {
            this.uscId = "USC111"
            this.voucher = mockVoucher
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.subtotal).isEqualByComparingTo(BigDecimal(30_000))
        assertThat(result.discount).isEqualByComparingTo(BigDecimal(3_000))
        assertThat(result.totalAmount).isEqualByComparingTo(BigDecimal(27_000))
    }

    /**
     * A PERCENTAGE voucher above 100% must be capped at the subtotal.
     */
    @Test
    fun `getDetails, percentage voucher is capped at subtotal`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.REPAIR, "Test", BigDecimal("15000"))
        val mockVoucher = Voucher(
            "TOOMUCH",
            VoucherType.DISCOUNT,
            AmountType.PERCENTAGE,
            BigDecimal(150),
            OffsetDateTime.now().plusDays(1)
        )
        val mockOrder = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.PENDING_CONFIRMATION, 1).apply {
            this.uscId = "USC111"
            this.voucher = mockVoucher
        }
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        val result = orderService.getDetails(1L, "USC111")
        assertThat(result.discount).isEqualByComparingTo(BigDecimal(15_000))
        assertThat(result.totalAmount).isEqualByComparingTo(BigDecimal.ZERO)
    }

    @Test
    fun `create, total pairs must be at least one`() {
        assertThrows<IllegalArgumentException> {
            orderService.create(1L, 1L, listOf(), ServiceType.REPAIR, 0)
        }
        verify(mockOrderRepository, never()).save(any<Order>())
    }

    @Test
    fun `create, more sneakers than pairs is rejected`() {
        assertThrows<IllegalArgumentException> {
            orderService.create(1L, 1L, listOf(1L, 2L, 3L), ServiceType.REPAIR, 2)
        }
        verify(mockOrderRepository, never()).save(any<Order>())
    }

    @Test
    fun `confirm, moves the order to PENDING and consumes the voucher`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockOrder = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.PENDING_CONFIRMATION, 2)
            .apply { this.uscId = "USC111" }
        val voucher = Voucher("VOUCHX1", VoucherType.FREE_PAIR, AmountType.AMOUNT, BigDecimal(1), OffsetDateTime.now())
        // -- mock --
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockVoucherService.get(any<String>())).thenReturn(voucher)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        // -- execute --
        orderService.confirm(1L, "USC111", TransactionMethod.CASH_ON_DELIVERY, "VOUCHX1")

        // -- verify --
        assertThat(mockOrder.status).isEqualTo(OrderStatus.PENDING)
        assertThat(mockOrder.voucher).isSameAs(voucher)
        verify(mockVoucherService).consume(voucher)
        val captor = argumentCaptor<EventNewTransactionRequest>()
        verify(mockOrderEventPublisher).publish(captor.capture())
        assertThat(captor.firstValue.method).isEqualTo(TransactionMethod.CASH_ON_DELIVERY)
        assertThat(captor.firstValue.finalAmount).isEqualByComparingTo(BigDecimal(15_000))
    }

    @Test
    fun `confirm, blank voucher code is ignored`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockOrder = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.PENDING_CONFIRMATION, 1)
            .apply { this.uscId = "USC111" }
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        orderService.confirm(1L, "USC111", TransactionMethod.CASH_ON_DELIVERY, " ")

        verify(mockVoucherService, never()).get(any<String>())
        assertThat(mockOrder.status).isEqualTo(OrderStatus.PENDING)
    }

    @Test
    fun `confirm, an already confirmed order cannot be confirmed again`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockOrder = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.PENDING, 1)
            .apply { this.uscId = "USC111" }
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        assertThrows<InvalidOrderStatusException> {
            orderService.confirm(1L, "USC111", TransactionMethod.CASH_ON_DELIVERY, null)
        }

        verify(mockOrderRepository, never()).save(any<Order>())
        verify(mockOrderEventPublisher, never()).publish(any<EventNewTransactionRequest>())
    }

    @Test
    fun `cancel, success cancels the transaction and releases the voucher`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val voucher = Voucher("VOUCHX1", VoucherType.FREE_PAIR, AmountType.AMOUNT, BigDecimal(1), OffsetDateTime.now())
        val mockOrder = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.PENDING, 1).apply {
            this.uscId = "USC111"
            this.voucher = voucher
        }
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)
        whenever(mockOrderRepository.save(any<Order>())).thenAnswer { it.getArgument<Order>(0) }

        orderService.cancel(1L, "USC111")

        assertThat(mockOrder.status).isEqualTo(OrderStatus.CANCELED)
        verify(mockTransactionService).cancel(mockOrder)
        verify(mockVoucherService).release(voucher)
    }

    @Test
    fun `cancel, not allowed after pickup`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val mockOrder = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.ON_PICKUP, 1)
            .apply { this.uscId = "USC111" }
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(mockOrder)

        assertThrows<InvalidOrderStatusException> { orderService.cancel(1L, "USC111") }

        assertThat(mockOrder.status).isEqualTo(OrderStatus.ON_PICKUP)
        verify(mockTransactionService, never()).cancel(any<Order>())
    }

    @Test
    fun `getDetails, includes status, sneakers and payment information`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val order = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.ON_PICKUP, 1).apply {
            this.uscId = "USC111"
        }
        val sneaker = Sneaker(mockAccount, "nike", "white").apply { this.id = 7L }
        order.orderSneakers = setOf(OrderSneaker(sneaker, order))
        val transaction = Transaction(order, BigDecimal(15_000), BigDecimal.ZERO).apply {
            this.method = TransactionMethod.CASH_ON_DELIVERY
            this.status = TransactionStatus.UNPAID
        }
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(order)
        whenever(mockTransactionService.findByOrder(order)).thenReturn(transaction)

        val result = orderService.getDetails(1L, "USC111")

        assertThat(result.status).isEqualTo(OrderStatus.ON_PICKUP)
        assertThat(result.nextStatuses).containsExactlyInAnyOrder(OrderStatus.CLEANING, OrderStatus.CANCELED)
        assertThat(result.isCancelable).isFalse
        assertThat(result.sneakers).hasSize(1)
        assertThat(result.sneakers.first().brand).isEqualTo("nike")
        assertThat(result.paymentMethod).isEqualTo(TransactionMethod.CASH_ON_DELIVERY)
        assertThat(result.paymentStatus).isEqualTo(TransactionStatus.UNPAID)
        assertThat(result.createdAt).isNotNull
    }

    @Test
    fun `getDetails, unconfirmed order has no payment information`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        val order = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.PENDING_CONFIRMATION, 1)
            .apply { this.uscId = "USC111" }
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findByUscIdAndAccount(any<String>(), any<Account>())).thenReturn(order)
        whenever(mockTransactionService.findByOrder(order)).thenReturn(null)

        val result = orderService.getDetails(1L, "USC111")

        assertThat(result.paymentMethod).isNull()
        assertThat(result.paymentStatus).isNull()
        assertThat(result.isCancelable).isTrue
    }

    @Test
    fun `findAll, without status filter returns all orders of the account`() {
        val mockAccount = mock<Account>()
        val mockCatalog = Catalog(ServiceType.RAPID_CLEANING, "Test", BigDecimal("45000"))
        val order = Order(mockAccount, createMockAddress(), mockCatalog, OrderStatus.CLEANING, 2)
            .apply { this.uscId = "USC222" }
        val pageable = PageRequest.of(0, 10)
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findAllByAccount(mockAccount, pageable)).thenReturn(PageImpl(listOf(order)))

        val result = orderService.findAll(1L, null, pageable)

        assertThat(result.content).hasSize(1)
        val summary = result.content.first()
        assertThat(summary.uscId).isEqualTo("USC222")
        assertThat(summary.status).isEqualTo(OrderStatus.CLEANING)
        assertThat(summary.totalAmount).isEqualByComparingTo(BigDecimal(90_000))
        verify(mockOrderRepository, never()).findAllByAccountAndStatus(any(), any(), any())
    }

    @Test
    fun `findAll, with status filter`() {
        val mockAccount = mock<Account>()
        val pageable = PageRequest.of(0, 10)
        whenever(mockAccountService.get(any<Long>())).thenReturn(mockAccount)
        whenever(mockOrderRepository.findAllByAccountAndStatus(mockAccount, OrderStatus.DELIVERED, pageable))
            .thenReturn(PageImpl(listOf()))

        val result = orderService.findAll(1L, OrderStatus.DELIVERED, pageable)

        assertThat(result.content).isEmpty()
        verify(mockOrderRepository).findAllByAccountAndStatus(mockAccount, OrderStatus.DELIVERED, pageable)
    }

    @Test
    fun `updateStatus, moves the order to the next status`() {
        val order = createOrder(OrderStatus.PENDING)
        whenever(mockOrderRepository.findByUscId("USC111")).thenReturn(order)
        whenever(mockOrderRepository.save(any<Order>())).thenAnswer { it.getArgument<Order>(0) }

        val result = orderService.updateStatus("USC111", OrderStatus.ON_PICKUP)

        assertThat(result.status).isEqualTo(OrderStatus.ON_PICKUP)
        verify(mockOrderRepository).save(order)
        verify(mockTransactionService, never()).cancel(any<Order>())
    }

    @Test
    fun `updateStatus, invalid transition is rejected`() {
        val order = createOrder(OrderStatus.PENDING)
        whenever(mockOrderRepository.findByUscId("USC111")).thenReturn(order)

        assertThrows<InvalidOrderStatusException> { orderService.updateStatus("USC111", OrderStatus.DELIVERED) }

        assertThat(order.status).isEqualTo(OrderStatus.PENDING)
        verify(mockOrderRepository, never()).save(any<Order>())
    }

    @Test
    fun `updateStatus, backoffice cannot confirm on behalf of the customer`() {
        val order = createOrder(OrderStatus.PENDING_CONFIRMATION)
        whenever(mockOrderRepository.findByUscId("USC111")).thenReturn(order)

        assertThrows<InvalidOrderStatusException> { orderService.updateStatus("USC111", OrderStatus.PENDING) }
    }

    @Test
    fun `updateStatus, canceling cancels the transaction`() {
        val order = createOrder(OrderStatus.ON_PICKUP)
        whenever(mockOrderRepository.findByUscId("USC111")).thenReturn(order)
        whenever(mockOrderRepository.save(any<Order>())).thenAnswer { it.getArgument<Order>(0) }

        orderService.updateStatus("USC111", OrderStatus.CANCELED)

        verify(mockTransactionService).cancel(order)
    }

    @Test
    fun `updateStatus, unknown order`() {
        whenever(mockOrderRepository.findByUscId(any<String>())).thenReturn(null)

        assertThrows<OrderNotFoundException> { orderService.updateStatus("NOPE", OrderStatus.ON_PICKUP) }
    }

    @Test
    fun `markAsPaid, marks the transaction as paid`() {
        val order = createOrder(OrderStatus.DELIVERED)
        val transaction = Transaction(order, BigDecimal(15_000), BigDecimal.ZERO).apply {
            this.status = TransactionStatus.PAID
        }
        whenever(mockOrderRepository.findByUscId("USC111")).thenReturn(order)
        whenever(mockTransactionService.markAsPaid(order)).thenReturn(transaction)

        val result = orderService.markAsPaid("USC111")

        assertThat(result.paymentStatus).isEqualTo(TransactionStatus.PAID)
    }

    @Test
    fun `markAsPaid, canceled or unconfirmed order cannot be paid`() {
        listOf(OrderStatus.CANCELED, OrderStatus.PENDING_CONFIRMATION).forEach { status ->
            whenever(mockOrderRepository.findByUscId("USC111")).thenReturn(createOrder(status))
            assertThrows<InvalidOrderStatusException> { orderService.markAsPaid("USC111") }
        }
        verify(mockTransactionService, never()).markAsPaid(any<Order>())
    }

    @Test
    fun `findAll for backoffice, filters by status`() {
        val pageable = PageRequest.of(0, 20)
        whenever(mockOrderRepository.findAllByStatus(OrderStatus.PENDING, pageable))
            .thenReturn(PageImpl(listOf(createOrder(OrderStatus.PENDING))))

        val result = orderService.findAll(OrderStatus.PENDING, pageable)

        assertThat(result.content).extracting<OrderStatus> { it.status }.containsExactly(OrderStatus.PENDING)
    }

    private fun createOrder(status: OrderStatus): Order {
        val catalog = Catalog(ServiceType.DEEP_CLEANING, "Test", BigDecimal("15000"))
        return Order(mock<Account>(), createMockAddress(), catalog, status, 1).apply { this.uscId = "USC111" }
    }

    private fun createMockAddress(): Address {
        val mockAccount = mock<Account>()
        val label = "My House"
        val line = "St Downtown"
        val city = "Jurong East"
        val district = "Jurong"
        val subdistrict = "Selong"
        val state = "Singapore"
        return Address(mockAccount, label, line, city, district, subdistrict, state).apply {
            this.id = Random(10L).nextLong()
        }
    }
}

