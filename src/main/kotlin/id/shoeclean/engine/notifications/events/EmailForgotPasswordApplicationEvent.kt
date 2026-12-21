package id.shoeclean.engine.notifications.events

/**
 * The application event class for notification forgot password.
 *
 * @param recipient the recipient email address.
 * @param tokenUid the one-time token to reset the password.
 * @author Ferdinand Sangap.
 * @since 2024-10-23
 */
class EmailForgotPasswordApplicationEvent(recipient: String, val tokenUid: String) : EmailApplicationEvent(recipient)
