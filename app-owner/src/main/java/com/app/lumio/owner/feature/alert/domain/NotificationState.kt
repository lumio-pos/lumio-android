package com.app.lumio.owner.feature.alert.domain

/** Whether alerts reach this phone. [Off] can still be answered in the app, [Blocked] only in the settings of Android. */
enum class NotificationState { On, Off, Blocked }

interface NotificationAccess {
    /**
     * [rationale] is what Android says about explaining the question. It is true after one refusal, and since
     * Android 14 also after the user switched notifications off in the settings.
     */
    suspend fun state(rationale: Boolean): NotificationState
}

/**
 * [asksPermission] is false below Android 13, where nothing but the settings turns notifications on.
 *
 * Android does not say that a second refusal was final. It gives no [rationale] then, as before the first
 * question, so [refusedBefore] tells the two apart. It stays true once notifications were on: Android 13 keeps
 * a final refusal while the settings switch them on and off again.
 */
fun notificationState(
    enabled: Boolean,
    channelBlocked: Boolean,
    asksPermission: Boolean,
    rationale: Boolean,
    refusedBefore: Boolean,
): NotificationState = when {
    enabled -> if (channelBlocked) NotificationState.Blocked else NotificationState.On
    !asksPermission -> NotificationState.Blocked
    rationale || !refusedBefore -> NotificationState.Off
    else -> NotificationState.Blocked
}
