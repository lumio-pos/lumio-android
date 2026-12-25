package com.app.lumio.owner.shared.subscription

import com.app.lumio.network.SubscriptionStatus
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** The days of a subscription are those of WIB, wherever the phone or the outlet is. */
val billingZone: ZoneId = ZoneId.of("Asia/Jakarta")

/** The subscription of the tenant, with the day in [billingZone] that the user is told. */
sealed interface Subscription {
    data class Trial(val lastDay: LocalDate) : Subscription

    data class Active(val lastDay: LocalDate) : Subscription

    /** Not paid. The tills stop selling on [stopsOn]. */
    data class Grace(val stopsOn: LocalDate) : Subscription

    /** The tills do not sell [since] this day. */
    data class ReadOnly(val since: LocalDate) : Subscription
}

/** Null for a state that this version does not know, and when the end that the state needs is missing. */
fun SubscriptionStatus.toSubscription(): Subscription? = when (state) {
    "trial" -> stateEndsAt?.let { Subscription.Trial(lastDayBefore(it)) }
    "active" -> stateEndsAt?.let { Subscription.Active(lastDayBefore(it)) }
    "grace" -> stateEndsAt?.let { Subscription.Grace(billingDay(it)) }
    "read_only" -> Subscription.ReadOnly(billingDay(changedAt))
    else -> null
}

/** An end at midnight does not count the day that starts then. */
private fun lastDayBefore(end: Instant): LocalDate =
    end.toJavaInstant().minusNanos(1).atZone(billingZone).toLocalDate()

private fun billingDay(instant: Instant): LocalDate =
    instant.toJavaInstant().atZone(billingZone).toLocalDate()
