package com.app.lumio.owner.feature.account.domain

import com.app.lumio.owner.shared.subscription.Subscription
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.time.Duration

/** [subscription] is null when this version of the app does not know its state. */
data class Account(
    val businessName: String,
    val email: String,
    val role: Role,
    val outletCount: Int,
    val subscription: Subscription?,
    val managesBilling: Boolean,
)

sealed interface Role {
    data object Owner : Role

    data object Manager : Role

    data object Cashier : Role

    /** A role that the business made itself, as it wrote the name. */
    data class Named(val name: String) : Role
}

interface AccountRepository {
    suspend fun load(): AccountResult
}

sealed interface AccountResult {
    data class Loaded(val account: Account) : AccountResult

    data object NoConnection : AccountResult

    /** The next try may come after [retryAfter] at the earliest. */
    data class Failed(val retryAfter: Duration = Duration.ZERO) : AccountResult
}

/** 0 on the last day, and null when it is over. */
fun daysLeft(lastDay: LocalDate, today: LocalDate): Int? =
    ChronoUnit.DAYS.between(today, lastDay).toInt().takeIf { it >= 0 }
