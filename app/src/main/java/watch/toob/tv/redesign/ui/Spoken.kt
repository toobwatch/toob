package watch.toob.tv.redesign.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import watch.toob.tv.R
import watch.toob.tv.redesign.data.VideoCard

@Composable
internal fun Modifier.spoken(text: () -> String?): Modifier {
    if (!rememberScreenReader()) return this
    return clearAndSetSemantics {
        contentDescription = text().orEmpty()
        liveRegion = LiveRegionMode.Assertive
    }
}

@Composable
internal fun rememberScreenReader(): Boolean {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var running by remember(manager) { mutableStateOf(speaks(manager)) }
    DisposableEffect(manager, owner) {
        val state = AccessibilityManager.AccessibilityStateChangeListener { running = speaks(manager) }
        val touch = AccessibilityManager.TouchExplorationStateChangeListener { running = speaks(manager) }
        val resumed = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) running = speaks(manager) }
        manager?.addAccessibilityStateChangeListener(state)
        manager?.addTouchExplorationStateChangeListener(touch)
        owner.lifecycle.addObserver(resumed)
        onDispose {
            manager?.removeAccessibilityStateChangeListener(state)
            manager?.removeTouchExplorationStateChangeListener(touch)
            owner.lifecycle.removeObserver(resumed)
        }
    }
    return running
}

private fun speaks(manager: AccessibilityManager?): Boolean {
    if (manager == null || !manager.isEnabled) return false
    if (manager.isTouchExplorationEnabled) return true
    return runCatching { manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN).isNotEmpty() }.getOrDefault(false)
}

internal fun spokenText(vararg parts: String?): String = parts.filterNot { it.isNullOrBlank() }.joinToString(", ")

internal fun VideoCard.speech(context: Context, vararg more: String?): String {
    val state = if (isLive) context.getString(R.string.toob_live) else duration
    return spokenText(improvedNow().title, channel, state, meta, *more)
}
