package id.shoeclean.engine.exceptions

/**
 * The custom exception class to indicate when the [Transaction] not found.
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class TransactionNotFoundException(message: String) : RuntimeException(message)
