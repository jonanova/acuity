package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/** Who wants to know about the back gesture. As on a phone, the last one gets it. */
val backHandlers = mutableListOf<() -> Unit>()

/** Stands in for the class of the same name in Android. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val handler = { current() }
        if (enabled) backHandlers += handler
        onDispose { backHandlers -= handler }
    }
}
