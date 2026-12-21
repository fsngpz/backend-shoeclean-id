package id.shoeclean.engine.exceptions

/**
 * The custom exception class to indicate the [Order] status cannot be moved into the requested status.
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
class InvalidOrderStatusException(message: String) : RuntimeException(message)
