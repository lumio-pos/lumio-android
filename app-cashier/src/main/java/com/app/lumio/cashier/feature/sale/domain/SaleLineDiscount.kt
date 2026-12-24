package com.app.lumio.cashier.feature.sale.domain

/**
 * A discount on a sale line, without the `applicationId` that it gets when the sale is written.
 * [amount] is the whole rupiah it takes off that line.
 */
data class SaleLineDiscount(
    val discountId: String,
    val name: String,
    val kind: SaleDiscountKind,
    val scope: DiscountScope,
    val origin: DiscountOrigin,
    val amount: Long,
)

/** Has no `buy_get`, because the server does not take a sale with that kind. */
enum class SaleDiscountKind { PERCENT, AMOUNT }

enum class DiscountScope { LINE, ORDER }

enum class DiscountOrigin { PRESET, MANUAL }
