package id.shoeclean.engine.orders

import id.shoeclean.engine.accounts.AccountRepository
import id.shoeclean.engine.authentications.jwt.JwtAuthEntryPoint
import id.shoeclean.engine.authentications.jwt.JwtAuthFilter
import id.shoeclean.engine.authentications.jwt.JwtService
import id.shoeclean.engine.authentications.users.CustomUserDetailService
import id.shoeclean.engine.authentications.users.UserService
import id.shoeclean.engine.configs.WebSecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.isNull
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.data.domain.PageImpl
import org.springframework.http.MediaType
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch

/**
 * The security test for [BackofficeOrderController]: only `ROLE_ADMIN` may manage orders.
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
@WebMvcTest(controllers = [BackofficeOrderController::class])
@Import(WebSecurityConfig::class, JwtAuthFilter::class, JwtAuthEntryPoint::class)
class BackofficeOrderControllerSecurityTest(@Autowired private val mockMvc: MockMvc) {

    @MockBean
    private lateinit var orderService: OrderService

    @MockBean
    private lateinit var userService: UserService

    @MockBean
    private lateinit var jwtService: JwtService

    @MockBean
    private lateinit var customUserDetailService: CustomUserDetailService

    @MockBean
    private lateinit var accountRepository: AccountRepository

    @Test
    fun `anonymous request is rejected with 401`() {
        mockMvc.get("/v1/backoffice/orders").andExpect { status { isUnauthorized() } }
        verify(orderService, never()).findAll(any<OrderStatus>(), any())
    }

    @Test
    fun `customer without admin role is rejected with 403`() {
        mockMvc.get("/v1/backoffice/orders") {
            with(user("customer@mail.com").authorities(SimpleGrantedAuthority("ROLE_USER")))
        }.andExpect { status { isForbidden() } }
    }

    @Test
    fun `admin can list orders`() {
        whenever(orderService.findAll(isNull(), any())).thenReturn(PageImpl(listOf()))

        mockMvc.get("/v1/backoffice/orders") {
            with(user("admin@mail.com").authorities(SimpleGrantedAuthority("ROLE_ADMIN")))
        }.andExpect { status { isOk() } }
    }

    @Test
    fun `admin update status without status field is a bad request`() {
        mockMvc.patch("/v1/backoffice/orders/USC1/status") {
            with(user("admin@mail.com").authorities(SimpleGrantedAuthority("ROLE_ADMIN")))
            contentType = MediaType.APPLICATION_JSON
            content = "{}"
        }.andExpect { status { isBadRequest() } }
    }
}
