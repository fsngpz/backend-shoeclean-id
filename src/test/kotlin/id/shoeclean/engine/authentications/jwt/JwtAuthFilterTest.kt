package id.shoeclean.engine.authentications.jwt

import id.shoeclean.engine.accounts.Account
import id.shoeclean.engine.accounts.AccountRepository
import id.shoeclean.engine.authentications.users.CustomUserDetailService
import id.shoeclean.engine.authentications.users.CustomUserDetails
import id.shoeclean.engine.configs.CustomHeaderHttpServletRequest
import id.shoeclean.engine.configs.getAccountId
import id.shoeclean.engine.exceptions.AccountNotFoundException
import jakarta.servlet.http.HttpServletRequest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import java.util.Base64

/**
 * The test class for [JwtAuthFilter].
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class JwtAuthFilterTest {
    private val secret = Base64.getEncoder().encodeToString(ByteArray(64) { it.toByte() })
    private val jwtService = JwtService(secret, 60_000)
    private val userDetailService = mock<CustomUserDetailService>()
    private val accountRepository = mock<AccountRepository>()
    private val filter = JwtAuthFilter(jwtService, userDetailService, accountRepository)

    // the user id and the account id are deliberately different
    private val user = CustomUserDetails(5L, "john@mail.com", "hash", listOf(SimpleGrantedAuthority("ROLE_USER")))
    private val account = mock<Account>().also { whenever(it.id).thenReturn(9L) }

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `valid token authenticates and exposes the account id, not the user id`() {
        whenever(userDetailService.loadUserByUsername("john@mail.com")).thenReturn(user)
        whenever(accountRepository.findByUserId(5L)).thenReturn(account)

        val forwarded = doFilter(bearer(jwtService.generateToken(user)))

        assertThat(SecurityContextHolder.getContext().authentication?.isAuthenticated).isTrue
        assertThat(forwarded.getHeader("ID")).isEqualTo("5")
        assertThat(forwarded.getAccountId()).isEqualTo(9L)
    }

    @Test
    fun `expired token leaves the request unauthenticated instead of throwing`() {
        val expiredToken = JwtService(secret, -1_000).generateToken(user)

        val forwarded = doFilter(bearer(expiredToken))

        assertThat(SecurityContextHolder.getContext().authentication).isNull()
        assertThat(forwarded.getHeader("ID")).isNull()
        verify(userDetailService, never()).loadUserByUsername(any())
    }

    @Test
    fun `token signed with another key is rejected`() {
        val otherSecret = Base64.getEncoder().encodeToString(ByteArray(64) { 7 })
        val forgedToken = JwtService(otherSecret, 60_000).generateToken(user)

        val forwarded = doFilter(bearer(forgedToken))

        assertThat(SecurityContextHolder.getContext().authentication).isNull()
        assertThat(forwarded.getHeader("ID")).isNull()
    }

    @Test
    fun `garbage token is rejected`() {
        val forwarded = doFilter(bearer("not-a-jwt"))

        assertThat(SecurityContextHolder.getContext().authentication).isNull()
        assertThat(forwarded.getHeader("ACCOUNT-ID")).isNull()
    }

    @Test
    fun `identity headers sent by the client are ignored`() {
        val request = MockHttpServletRequest().apply {
            addHeader("ID", "1")
            addHeader("account-id", "1")
        }

        val forwarded = doFilter(request)

        assertThat(forwarded.getHeader("ID")).isNull()
        assertThat(forwarded.getHeader("ACCOUNT-ID")).isNull()
        assertThat(forwarded.headerNames.toList().map { it.uppercase() }).doesNotContain("ID", "ACCOUNT-ID")
        assertThrows<AccountNotFoundException> { forwarded.getAccountId() }
    }

    @Test
    fun `user without account yet is authenticated but has no account id`() {
        whenever(userDetailService.loadUserByUsername("john@mail.com")).thenReturn(user)
        whenever(accountRepository.findByUserId(5L)).thenReturn(null)

        val forwarded = doFilter(bearer(jwtService.generateToken(user)))

        assertThat(forwarded.getHeader("ID")).isEqualTo("5")
        assertThrows<AccountNotFoundException> { forwarded.getAccountId() }
    }

    private fun bearer(token: String) = MockHttpServletRequest().apply {
        addHeader("Authorization", "Bearer $token")
    }

    private fun doFilter(request: MockHttpServletRequest): HttpServletRequest {
        val chain = MockFilterChain()
        filter.doFilter(request, MockHttpServletResponse(), chain)
        val forwarded = chain.request as HttpServletRequest
        assertThat(forwarded).isInstanceOf(CustomHeaderHttpServletRequest::class.java)
        return forwarded
    }
}
