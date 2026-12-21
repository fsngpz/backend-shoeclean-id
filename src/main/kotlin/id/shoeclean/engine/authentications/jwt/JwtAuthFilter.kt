package id.shoeclean.engine.authentications.jwt

import id.shoeclean.engine.accounts.AccountRepository
import id.shoeclean.engine.authentications.users.CustomUserDetailService
import id.shoeclean.engine.configs.CustomHeaderHttpServletRequest
import io.jsonwebtoken.JwtException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/**
 * The authentication filter class for Json Web Token.
 *
 * When the token is valid this filter authenticates the request and exposes the caller identity to the
 * controllers through the [CustomHeaderHttpServletRequest.USER_ID_HEADER] and
 * [CustomHeaderHttpServletRequest.ACCOUNT_ID_HEADER] headers. An invalid or expired token leaves the request
 * unauthenticated, so protected endpoints answer 401 through [JwtAuthEntryPoint].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-21
 */
@Component
class JwtAuthFilter(
    private val jwtService: JwtService,
    private val customUserDetailService: CustomUserDetailService,
    private val accountRepository: AccountRepository
) : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(this::class.java)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val customHeader = HashMap<String, String>()
        val authHeader = request.getHeader(HttpHeaders.AUTHORIZATION)

        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            val token = authHeader.substring(BEARER_PREFIX.length)
            try {
                authenticate(token, request, customHeader)
            } catch (e: JwtException) {
                log.debug("Rejected JWT: {}", e.message)
            } catch (e: IllegalArgumentException) {
                log.debug("Rejected JWT: {}", e.message)
            } catch (e: UsernameNotFoundException) {
                log.debug("JWT subject no longer exists: {}", e.message)
            }
        }
        // -- do customize the HttpServletRequest --
        val newRequest = CustomHeaderHttpServletRequest(request, customHeader)
        filterChain.doFilter(newRequest, response)
    }

    /**
     * a private function to validate the token and authenticate the request.
     *
     * @param token the JWT token.
     * @param request the [HttpServletRequest].
     * @param customHeader the map of the headers that will be exposed to the controllers.
     */
    private fun authenticate(token: String, request: HttpServletRequest, customHeader: MutableMap<String, String>) {
        val email = jwtService.extractEmail(token)
        val userId = jwtService.extractId(token)
        if (SecurityContextHolder.getContext().authentication != null) {
            return
        }
        val userDetails: UserDetails = customUserDetailService.loadUserByUsername(email)
        if (!jwtService.validateToken(token, userDetails)) {
            return
        }
        // -- setup instance AuthenticationToken --
        val authToken = UsernamePasswordAuthenticationToken(userDetails, null, userDetails.authorities)
        authToken.details = WebAuthenticationDetailsSource().buildDetails(request)
        SecurityContextHolder.getContext().authentication = authToken
        // -- expose the caller identity to the controllers --
        customHeader[CustomHeaderHttpServletRequest.USER_ID_HEADER] = userId
        userId.toLongOrNull()?.let { accountRepository.findByUserId(it) }?.id?.let {
            customHeader[CustomHeaderHttpServletRequest.ACCOUNT_ID_HEADER] = it.toString()
        }
    }

    companion object {
        private const val BEARER_PREFIX = "Bearer "
    }
}
