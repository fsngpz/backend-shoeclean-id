package id.shoeclean.engine.configs

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import java.util.Collections
import java.util.Enumeration

/**
 * The class to add custom header for [HttpServletRequest].
 *
 * The [RESERVED_HEADERS] carry the identity of the authenticated caller. They are only ever read from the
 * [customHeader] map set by the server, never from the incoming request, so a client cannot spoof them.
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-21
 */
class CustomHeaderHttpServletRequest(
    request: HttpServletRequest,
    private val customHeader: Map<String, String>
) : HttpServletRequestWrapper(request) {

    override fun getHeader(name: String): String? {
        customHeader[name]?.let { return it }
        return if (name.isReserved()) null else super.getHeader(name)
    }

    override fun getHeaders(name: String): Enumeration<String> {
        customHeader[name]?.let { return Collections.enumeration(listOf(it)) }
        return if (name.isReserved()) Collections.emptyEnumeration() else super.getHeaders(name)
    }

    override fun getHeaderNames(): Enumeration<String> {
        val originalHeaderNames = super.getHeaderNames().toList().filterNot { it.isReserved() }
        val customHeaderNames = customHeader.keys
        val allHeaderNames = LinkedHashSet<String>().apply {
            addAll(originalHeaderNames)
            addAll(customHeaderNames)
        }
        return Collections.enumeration(allHeaderNames)
    }

    private fun String.isReserved(): Boolean = RESERVED_HEADERS.any { it.equals(this, ignoreCase = true) }

    private fun Enumeration<String>.toList(): List<String> {
        val list = mutableListOf<String>()
        while (this.hasMoreElements()) {
            list.add(this.nextElement())
        }
        return list
    }

    companion object {
        /** the header that carries the authenticated user id. */
        const val USER_ID_HEADER = "ID"

        /** the header that carries the account id of the authenticated user. */
        const val ACCOUNT_ID_HEADER = "ACCOUNT-ID"

        val RESERVED_HEADERS = setOf(USER_ID_HEADER, ACCOUNT_ID_HEADER)
    }
}
