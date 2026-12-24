package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.owner.feature.dashboard.domain.LiveStatus
import com.app.lumio.owner.feature.dashboard.domain.TodayState
import com.app.lumio.owner.shared.stale.StaleReason
import com.app.lumio.owner.shared.subscription.Subscription
import java.time.Instant
import java.time.LocalDate

/** The one banner above the figures. */
sealed interface HomeBanner {
    data class Stale(val reason: StaleReason, val readAt: Instant) : HomeBanner

    /** The only one that the user can close. */
    data class Grace(val stopsOn: LocalDate) : HomeBanner

    data class ReadOnly(val since: LocalDate) : HomeBanner
}

/** Old figures come before the subscription. [closed] is the grace period whose banner the user closed. */
fun homeBanner(
    stale: HomeBanner.Stale?,
    subscription: Subscription?,
    closed: Subscription.Grace?,
): HomeBanner? = stale ?: when (subscription) {
    is Subscription.Grace -> if (subscription == closed) null else HomeBanner.Grace(subscription.stopsOn)
    is Subscription.ReadOnly -> HomeBanner.ReadOnly(subscription.since)
    is Subscription.Trial, is Subscription.Active, null -> null
}

/** Without figures the page itself says that they could not be loaded. */
internal fun TodayState.hasOldFigures(): Boolean =
    sales != null && status != LiveStatus.Live && status != LiveStatus.NotAllowed

/**
 * [notLiveForLong] keeps a short reconnect quiet. The banner [before] stays until the figures are live
 * again, or the page would jump and TalkBack would speak it once more.
 */
internal fun staleBanner(today: TodayState, notLiveForLong: Boolean, before: HomeBanner.Stale?): HomeBanner.Stale? {
    val sales = today.sales
    if (sales == null || !today.hasOldFigures()) return null
    val reason = when {
        today.status == LiveStatus.Offline -> StaleReason.Offline
        // Nobody knows yet whether Lumio answers.
        before != null && today.status == LiveStatus.Connecting -> before.reason
        notLiveForLong -> StaleReason.NoAnswer
        else -> before?.reason
    }
    return reason?.let { HomeBanner.Stale(it, sales.generatedAt) }
}
