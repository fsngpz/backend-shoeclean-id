package id.shoeclean.engine.notifications

import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Service
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * The service class to send the transactional emails.
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-23
 */
@Service
class EmailSenderService(
    private val mailSender: JavaMailSender,
    @Value("\${app.frontend.base-url}") private val frontendBaseUrl: String
) {

    fun sendRegistrationMail(to: String) {
        val subject = "Welcome to the Urban Sole Care, pal!"
        val body =
            """Hi there, we are happy to onboard you as our user!
                    Log in at ${frontendBaseUrl.trimEnd('/')}/login and you are officially one of the urban folks!"""
        sendEmail(to, subject, body)
    }

    /**
     * a function to send the email containing the link to reset the password.
     *
     * @param to the recipient email address.
     * @param tokenUid the one-time token to reset the password.
     */
    fun sendForgotPasswordMail(to: String, tokenUid: String) {
        val subject = "Reset your Urban Sole Care password"
        val token = URLEncoder.encode(tokenUid, StandardCharsets.UTF_8)
        val link = "${frontendBaseUrl.trimEnd('/')}/reset-password?token=$token"
        val body =
            """Hi there, we heard you are requesting to reset the password.
                    Open this link to choose a new password: $link
                    If you did not request this, you can ignore this email. Cheers, have a great day!"""
        sendEmail(to, subject, body)
    }

    private fun sendEmail(to: String, subject: String, body: String) {
        val message = SimpleMailMessage()
        message.setTo(to)
        message.subject = subject
        message.text = body
        mailSender.send(message)
    }
}
