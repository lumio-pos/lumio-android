package com.app.lumio.cashier.feature.sale.domain

/** What an offer reads of a line in the cart. Amounts are whole rupiah. */
data class CartLine(
    val id: String,
    val position: Int,
    val itemId: String,
    val quantity: Int,
    val listUnitPrice: Long,
    val modifierPriceDeltas: List<Long>,
    /** False for an open price item and for a service. */
    val isGoods: Boolean,
) {
    val unitPrice: Long
        get() = (listUnitPrice + modifierPriceDeltas.sum()).coerceAtLeast(0)
}
