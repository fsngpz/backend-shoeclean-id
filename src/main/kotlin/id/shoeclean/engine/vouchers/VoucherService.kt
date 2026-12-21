package id.shoeclean.engine.vouchers

import id.shoeclean.engine.exceptions.VoucherNotFoundException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service

/**
 * The service class to handle feature related to [Voucher].
 *
 * @author Ferdinand Sangap.
 * @since 2024-10-31
 */
@Service
class VoucherService(private val voucherRepository: VoucherRepository) {

    /**
     * a function to get the [Voucher] using the unique identifier.
     *
     * @param id the voucher unique identifier.
     * @return the [Voucher] instance.
     */
    fun get(id: Long): Voucher {
        return voucherRepository.findByIdOrNull(id) ?: throw VoucherNotFoundException("no voucher found for id $id")
    }

    /**
     * a function to handle retrieving the [Voucher] using the code. this function also will check the quota
     * and expiry date of the [Voucher].
     *
     * @param code the code of [Voucher].
     * @return the [Voucher]
     */
    fun get(code: String): Voucher {
        val voucher = voucherRepository.findByCode(code) ?: throw VoucherNotFoundException("no voucher found for $code")
        // -- check the quota and expiry date of voucher --
        voucher.checkQuota()
        voucher.checkExpired()
        // -- return the voucher --
        return voucher
    }

    /**
     * a function to consume one quota of the [Voucher]. This function is called when an order using the voucher
     * is confirmed.
     *
     * @param voucher the [Voucher] instance.
     * @return the updated [Voucher].
     */
    fun consume(voucher: Voucher): Voucher {
        // -- make sure the voucher is still usable --
        voucher.checkQuota()
        voucher.checkExpired()
        // -- decrease the quota --
        voucher.quantity -= 1
        return voucherRepository.save(voucher)
    }

    /**
     * a function to give back one quota of the [Voucher], e.g. when the order using it is canceled.
     *
     * @param voucher the [Voucher] instance.
     * @return the updated [Voucher].
     */
    fun release(voucher: Voucher): Voucher {
        voucher.quantity += 1
        return voucherRepository.save(voucher)
    }
}
