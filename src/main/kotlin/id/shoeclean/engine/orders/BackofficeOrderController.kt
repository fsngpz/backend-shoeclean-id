package id.shoeclean.engine.orders

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The REST Controller for the backoffice to manage the [Order]. Protected by `ROLE_ADMIN` in the
 * [id.shoeclean.engine.configs.WebSecurityConfig].
 *
 * @author Ferdinand Sangap.
 * @since 2026-12-21
 */
@RestController
@RequestMapping("/v1/backoffice/orders")
@Tag(name = "Backoffice Orders API")
class BackofficeOrderController(private val orderService: OrderService) {

    /**
     * a GET mapping to list all orders, newest first.
     *
     * @param status the optional [OrderStatus] to filter the orders.
     * @param pageable the [Pageable].
     * @return the [Page] of [OrderSummaryResponse].
     */
    @GetMapping
    @Operation(summary = "List all orders")
    fun findAll(
        @RequestParam status: OrderStatus?,
        @PageableDefault(size = 20, sort = ["createdAt"], direction = Sort.Direction.DESC) pageable: Pageable
    ): Page<OrderSummaryResponse> {
        return orderService.findAll(status, pageable)
    }

    /**
     * a GET mapping to get the details of any order.
     *
     * @param uscId the urban sole care unique identifier.
     * @return the [OrderDetailResponse].
     */
    @GetMapping("/{uscId}")
    @Operation(summary = "Get the details of an order")
    fun get(@PathVariable uscId: String): OrderDetailResponse {
        return orderService.getDetails(uscId)
    }

    /**
     * a PATCH mapping to move the order to the next status.
     *
     * @param uscId the urban sole care unique identifier.
     * @param request the [OrderStatusRequest].
     * @return the updated [OrderDetailResponse].
     */
    @PatchMapping("/{uscId}/status")
    @Operation(summary = "Update the status of an order")
    fun updateStatus(@PathVariable uscId: String, @RequestBody request: OrderStatusRequest): OrderDetailResponse {
        requireNotNull(request.status) {
            "field status cannot be null"
        }
        return orderService.updateStatus(uscId, request.status)
    }

    /**
     * a POST mapping to mark the payment of the order as paid, e.g. when the courier collected the cash.
     *
     * @param uscId the urban sole care unique identifier.
     * @return the updated [OrderDetailResponse].
     */
    @PostMapping("/{uscId}/payment/paid")
    @Operation(summary = "Mark the payment of an order as paid (manual payment / Cash on Delivery)")
    fun markAsPaid(@PathVariable uscId: String): OrderDetailResponse {
        return orderService.markAsPaid(uscId)
    }
}
