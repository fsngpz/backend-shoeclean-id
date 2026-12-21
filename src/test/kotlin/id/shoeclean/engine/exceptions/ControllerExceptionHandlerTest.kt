package id.shoeclean.engine.exceptions

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.springframework.http.HttpInputMessage
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException

/**
 * The test class for [ControllerExceptionHandler].
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class ControllerExceptionHandlerTest {
    private val handler = ControllerExceptionHandler()

    @Test
    fun `resource not found exceptions are mapped to 404`() {
        listOf(
            AccountNotFoundException("no account"),
            VoucherNotFoundException("no voucher"),
            TransactionNotFoundException("no transaction")
        ).forEach {
            val response = handler.handleResourceNotFoundException(it)
            assertThat(response.statusCode).isEqualTo(HttpStatus.NOT_FOUND)
            assertThat(response.body?.type).isEqualTo(it.javaClass.simpleName)
            assertThat(response.body?.message).isEqualTo(it.message)
        }
    }

    @Test
    fun `voucher expired is mapped to 400`() {
        val response = handler.handleVoucherExpiredException(VoucherExpiredException("expired"))
        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(response.body?.type).isEqualTo("VoucherExpiredException")
    }

    @Test
    fun `conflict exceptions are mapped to 409`() {
        listOf(
            InvalidOrderStatusException("cannot move"),
            DuplicateTransactionException("duplicate")
        ).forEach {
            val response = handler.handleConflictException(it)
            assertThat(response.statusCode).isEqualTo(HttpStatus.CONFLICT)
            assertThat(response.body?.type).isEqualTo(it.javaClass.simpleName)
        }
    }

    @Test
    fun `malformed body is mapped to 400 without leaking parser details`() {
        val exception = HttpMessageNotReadableException("JSON parse error: secret detail", mock<HttpInputMessage>())
        val response = handler.handleHttpMessageNotReadableException(exception)
        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(response.body?.message).isEqualTo("malformed request body")
    }

    @Test
    fun `general exception is mapped to 500`() {
        val response = handler.handleGeneralException(Exception("boom"))
        assertThat(response.statusCode).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
    }
}
