package id.shoeclean.engine.configs

import id.shoeclean.engine.exceptions.AccountNotFoundException
import jakarta.servlet.http.HttpServletRequest

/**
 * an extension function to get the account id of the authenticated caller. The value is resolved from the JWT
 * by [id.shoeclean.engine.authentications.jwt.JwtAuthFilter].
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 * @return the account unique identifier.
 */
fun HttpServletRequest.getAccountId(): Long {
    return this.getHeader(CustomHeaderHttpServletRequest.ACCOUNT_ID_HEADER)?.toLongOrNull()
        ?: throw AccountNotFoundException("no account is linked to the current user")
}
