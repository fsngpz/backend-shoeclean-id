package id.shoeclean.engine.authentications

import id.shoeclean.engine.authentications.roles.RoleResponse
import id.shoeclean.engine.configs.CustomHeaderHttpServletRequest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.security.authentication.BadCredentialsException

/**
 * The test class for [AuthenticationController].
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class AuthenticationControllerTest {
    private val service = mock<AuthenticationService>()
    private val controller = AuthenticationController(service)

    @Test
    fun `getRoles, without an authenticated user answers 401 instead of failing`() {
        val request = CustomHeaderHttpServletRequest(MockHttpServletRequest(), emptyMap())

        assertThrows<BadCredentialsException> { controller.getRoles(request) }
    }

    @Test
    fun `getRoles, with authenticated user`() {
        val request = CustomHeaderHttpServletRequest(MockHttpServletRequest(), mapOf("ID" to "5"))
        whenever(service.getRoles(5L)).thenReturn(RoleResponse(listOf("ROLE_USER")))

        assertThat(controller.getRoles(request).roles).containsExactly("ROLE_USER")
    }
}
