package com.app.lumio.cashier.feature.sale.domain

import java.time.LocalDate

/**
 * A discount of the kind `buy_get`, such as buy 2 get 1. The till gives it, the cashier does not pick it.
 * It has no active flag: the till holds only discounts that are on, because the pull deletes the others.
 */
data class BuyGetOffer(
    val id: String,
    val name: String,
    val period: DiscountPeriod,
    val buyQuantity: Int,
    val getQuantity: Int,
    val itemIds: Set<String>,
)

/**
 * The discounts for the free units in the cart, by the id of their line. On the line each one comes
 * before the discounts that the cashier picked.
 *
 * The rules are in `docs/contract/selling-settings.md` of lumio-api, "Discount". The server does not
 * work an offer out again.
 */
fun List<BuyGetOffer>.discountsFor(lines: List<CartLine>, businessDate: LocalDate): Map<String, SaleLineDiscount> {
    // By id, because the lowest id wins when two offers take off the same.
    val running = filter { businessDate in it.period }.sortedBy { it.id }
    return buildMap {
        for ((itemId, linesOfItem) in lines.filter { it.isGoods }.groupBy { it.itemId }) {
            running.filter { itemId in it.itemIds }
                .map { it.discountsFor(linesOfItem) }
                .maxByOrNull { discounts -> discounts.values.sumOf { it.amount } }
                ?.let(::putAll)
        }
    }
}

private fun BuyGetOffer.discountsFor(linesOfItem: List<CartLine>): Map<String, SaleLineDiscount> = buildMap {
    val units = linesOfItem.sumOf { it.quantity.toLong() }
    var freeUnits = units / (buyQuantity + getQuantity) * getQuantity
    for (line in linesOfItem.sortedWith(compareBy({ it.unitPrice }, { it.position }))) {
        val freeOnLine = minOf(freeUnits, line.quantity.toLong())
        freeUnits -= freeOnLine
        val amount = freeOnLine * line.unitPrice
        if (amount > 0) {
            val discount = SaleLineDiscount(
                discountId = id,
                name = name,
                kind = SaleDiscountKind.AMOUNT,
                scope = DiscountScope.LINE,
                origin = DiscountOrigin.PRESET,
                amount = amount,
            )
            put(line.id, discount)
        }
    }
}
