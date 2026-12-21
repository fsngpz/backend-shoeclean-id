package id.shoeclean.engine.configs

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest

/**
 * The test class for [CustomHeaderHttpServletRequest].
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class CustomHeaderHttpServletRequestTest {

    @Test
    fun `custom headers override the request and normal headers pass through`() {
        val original = MockHttpServletRequest().apply {
            addHeader("ID", "999")
            addHeader("X-Trace", "abc")
        }

        val request = CustomHeaderHttpServletRequest(original, mapOf("ID" to "5"))

        assertThat(request.getHeader("ID")).isEqualTo("5")
        assertThat(request.getHeaders("ID").toList()).containsExactly("5")
        assertThat(request.getHeader("X-Trace")).isEqualTo("abc")
    }

    @Test
    fun `reserved headers are never read from the client, in any casing`() {
        val original = MockHttpServletRequest().apply {
            addHeader("Id", "999")
            addHeader("Account-Id", "999")
        }

        val request = CustomHeaderHttpServletRequest(original, emptyMap())

        assertThat(request.getHeader("ID")).isNull()
        assertThat(request.getHeader("ACCOUNT-ID")).isNull()
        assertThat(request.getHeader("account-id")).isNull()
        assertThat(request.getHeaders("ID").hasMoreElements()).isFalse
        assertThat(request.headerNames.toList()).isEmpty()
    }
}
