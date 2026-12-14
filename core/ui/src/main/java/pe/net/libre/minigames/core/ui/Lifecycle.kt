package pe.net.libre.minigames.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Calls [onForeground] when the game is in front and [onBackground] when it leaves,
 * either because the app went to the background or the game was closed.
 *
 * The callbacks run synchronously on the lifecycle event, so [onBackground] is a safe
 * place to save. Recomposition is not, because frames stop once the app is hidden.
 */
@Composable
fun ForegroundEffect(onForeground: () -> Unit, onBackground: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val foreground by rememberUpdatedState(onForeground)
    val background by rememberUpdatedState(onBackground)
    DisposableEffect(lifecycle) {
        var inFront = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { inFront = true; foreground() }
                Lifecycle.Event.ON_PAUSE -> { inFront = false; background() }
                else -> Unit
            }
        }
        // Adding the observer replays ON_RESUME if the app is already resumed.
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (inFront) background()
        }
    }
}
