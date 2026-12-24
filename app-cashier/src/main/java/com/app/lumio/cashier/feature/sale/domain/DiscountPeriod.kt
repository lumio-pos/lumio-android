package com.app.lumio.cashier.feature.sale.domain

import java.time.LocalDate

/** The first and the last business date of a discount, both included. Null has no limit. */
data class DiscountPeriod(val startsOn: LocalDate?, val endsOn: LocalDate?) {
    operator fun contains(businessDate: LocalDate): Boolean =
        (startsOn == null || businessDate >= startsOn) && (endsOn == null || businessDate <= endsOn)
}
