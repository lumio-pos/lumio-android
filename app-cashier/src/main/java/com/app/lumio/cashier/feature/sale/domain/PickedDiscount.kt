package com.app.lumio.cashier.feature.sale.domain

private const val MAX_DISCOUNTS_OF_A_LINE = 5

/** A discount that the cashier picked for one line, or for the order when [lineId] is null. */
data class PickedDiscount(val applicationId: String, val lineId: String?)

/**
 * The picked discounts to take off, because the lines in [lineIdsWithOffer] have an offer and would
 * get a sixth discount. [picked] is in the order of picking, and what was picked first stays.
 */
fun picksOverTheLimit(picked: List<PickedDiscount>, lineIdsWithOffer: Set<String>): List<PickedDiscount> {
    val kept = mutableListOf<PickedDiscount>()
    val takenOff = mutableListOf<PickedDiscount>()
    for (pick in picked) {
        val fits = lineIdsWithOffer.none { lineId ->
            pick.isOn(lineId) && kept.count { it.isOn(lineId) } == MAX_DISCOUNTS_OF_A_LINE - 1
        }
        if (fits) kept += pick else takenOff += pick
    }
    return takenOff
}

/** An order discount is spread over all lines, so it counts on each of them. */
private fun PickedDiscount.isOn(lineId: String) = this.lineId == null || this.lineId == lineId
