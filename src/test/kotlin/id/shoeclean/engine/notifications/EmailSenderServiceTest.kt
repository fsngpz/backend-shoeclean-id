package id.shoeclean.engine.notifications

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender

/**
 * The test class of [EmailSenderService].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-23
 */
class EmailSenderServiceTest {
    private val mailSender = mock<JavaMailSender>()
    private val service = EmailSenderService(mailSender, "https://urbansolecare.com/")

    @Test
    fun `forgot password email contains the reset link with the token`() {
        service.sendForgotPasswordMail("john@mail.com", "abc-123")

        val captor = argumentCaptor<SimpleMailMessage>()
        verify(mailSender).send(captor.capture())
        val message = captor.firstValue
        assertThat(message.to).containsExactly("john@mail.com")
        assertThat(message.text).contains("https://urbansolecare.com/reset-password?token=abc-123")
    }

    @Test
    fun `token is url encoded`() {
        service.sendForgotPasswordMail("john@mail.com", "a b&c")

        val captor = argumentCaptor<SimpleMailMessage>()
        verify(mailSender).send(captor.capture())
        assertThat(captor.firstValue.text).contains("token=a+b%26c")
    }

    @Test
    fun `registration email is sent to the user`() {
        service.sendRegistrationMail("john@mail.com")

        val captor = argumentCaptor<SimpleMailMessage>()
        verify(mailSender).send(captor.capture())
        assertThat(captor.firstValue.to).containsExactly("john@mail.com")
        assertThat(captor.firstValue.text).contains("https://urbansolecare.com/login")
    }
}
