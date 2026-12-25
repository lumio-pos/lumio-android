package com.app.lumio.owner.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout

/**
 * Lets touches through to the page below while [shows] is false. A page that was closed fades out on top of the
 * one that comes back, and `NavDisplay` has no way to change that order.
 *
 * Compose has no switch for this either: a page that ignores or consumes a touch still keeps it from the page
 * below. So the page lies beside the screen, where no touch finds it, and is drawn where it was.
 */
@Composable
internal fun TouchableWhile(shows: () -> Boolean, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .drawWithContent {
                translate(left = if (shows()) 0f else 2 * size.width) { this@drawWithContent.drawContent() }
            }
            .layout { measurable, constraints ->
                val page = measurable.measure(constraints)
                layout(page.width, page.height) { page.place(x = if (shows()) 0 else -2 * page.width, y = 0) }
            },
        propagateMinConstraints = true,
    ) {
        content()
    }
}

/**
 * Drops the second tap of a double tap when the first one changed the [page]. The next page has its back
 * button at the same place, so a double tap there would close two pages. A tap elsewhere is a new one.
 */
internal fun Modifier.keepDoubleTapsOnOnePage(page: () -> Any): Modifier = pointerInput(Unit) {
    val reach = viewConfiguration.minimumTouchTargetSize.toSize().minDimension
    var tappedPage: Any? = null
    var lastUp: PointerInputChange? = null
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val isSecondTap = lastUp?.let {
            down.uptimeMillis - it.uptimeMillis < viewConfiguration.doubleTapTimeoutMillis &&
                (down.position - it.position).getDistance() < reach
        } == true
        if (isSecondTap && page() != tappedPage) down.consume() else tappedPage = page()
        lastUp = waitForUpOrCancellation(PointerEventPass.Initial)
    }
}
