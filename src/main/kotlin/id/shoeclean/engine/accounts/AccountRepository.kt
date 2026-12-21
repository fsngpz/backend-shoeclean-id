package id.shoeclean.engine.accounts

import org.springframework.data.jpa.repository.JpaRepository

/**
 * The interface represent the repository of [Account].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-23
 */
interface AccountRepository : JpaRepository<Account, Long> {

    /**
     * a method to find the [Account] that belongs to a user.
     *
     * @param userId the user unique identifier.
     * @return the [Account] or null.
     */
    fun findByUserId(userId: Long): Account?
}
