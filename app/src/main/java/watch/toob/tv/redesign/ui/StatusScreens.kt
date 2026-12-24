@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.common.R as CR
import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import watch.toob.tv.redesign.youtube.Connection

@Composable
internal fun loadErrorText(text: Int = R.string.toob_feed_failed): String {
    val context = LocalContext.current
    val connected = remember { Connection.isOnline(context) }
    return stringResource(if (connected) text else R.string.toob_no_internet)
}

@Composable
internal fun StatusScreen(
    title: String,
    subtitle: String?,
    button: String?,
    active: Boolean,
    onUp: () -> Unit,
    icon: ImageVector = Icons.Filled.Info,
    onBack: (() -> Boolean)? = null,
    onEnter: () -> Unit = {},
) {
    if (button == null) NothingToFocus(active, onUp)
    RegisterKeys(active, onBack, speak = { spokenText(title, subtitle, button) }) { k ->
        when {
            k == Key.DirectionUp -> onUp()
            k.isEnter() && button != null -> onEnter()
            else -> return@RegisterKeys false
        }
        true
    }
    val pulse = rememberPulseState(1800)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 120.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(76.dp).staggerIn(0).drawBehind { drawCircle(Color.White.copy(alpha = 0.05f + 0.04f * pulse.value)) },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(34.dp)) }
        Spacer(Modifier.height(18.dp))
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.staggerIn(100))
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                subtitle, color = AppColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp,
                textAlign = TextAlign.Center, maxLines = 4, modifier = Modifier.staggerIn(200),
            )
        }
        if (button != null) {
            Spacer(Modifier.height(22.dp))
            FocusedButton(button, Modifier.staggerIn(300), pulse = active, focused = active)
        }
    }
}

@Composable
internal fun SignInPrompt(sectionTitle: String, active: Boolean, onUp: () -> Unit, onSignIn: (() -> Unit)?) =
    if (onSignIn == null) StatusScreen(sectionTitle, stringResource(CR.string.toob_child_mode_blocked), null, active, onUp)
    else StatusScreen(
        title = stringResource(R.string.toob_signin_title),
        subtitle = stringResource(R.string.toob_signin_needed, sectionTitle),
        button = stringResource(R.string.toob_signin_button),
        active = active,
        onUp = onUp,
        icon = Icons.Filled.AccountCircle,
        onEnter = onSignIn,
    )

@Composable
internal fun FocusedButton(label: String, modifier: Modifier = Modifier, pulse: Boolean = true, focused: Boolean = true) {
    val p = if (pulse) rememberPulseState(1400) else null
    Box(
        modifier
            .graphicsLayer { val s = if (focused) 1.04f + 0.02f * (p?.value ?: 0f) else 1f; scaleX = s; scaleY = s }
            .background(if (focused) Color.White else Color(0x2EFFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 26.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (focused) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

@Composable
internal fun LoadingView(active: Boolean, onUp: () -> Unit, onBack: (() -> Boolean)? = null) {
    val loading = stringResource(R.string.toob_loading)
    RegisterKeys(active, onBack, speak = { loading }) { k ->
        if (k == Key.DirectionUp) { onUp(); true } else false
    }
    Skeleton()
}

@Composable
internal fun Skeleton() {
    val pulse = rememberPulseState(900)
    fun Modifier.block(alpha: () -> Float, corner: Int) =
        drawBehind { drawRoundRect(AppColors.SurfaceRaised.copy(alpha = alpha().coerceIn(0f, 1f)), cornerRadius = CornerRadius(corner.dp.toPx())) }
    Column(Modifier.fillMaxSize().padding(start = StartX, top = 100.dp)) {
        Box(Modifier.width(120.dp).height(10.dp).block({ (0.5f + 0.5f * pulse.value) * 0.6f }, 5))
        Spacer(Modifier.height(14.dp))
        Box(Modifier.width(360.dp).height(34.dp).block({ 0.5f + 0.5f * pulse.value }, 6))
        Spacer(Modifier.height(10.dp))
        Box(Modifier.width(240.dp).height(34.dp).block({ 0.5f + 0.5f * pulse.value }, 6))
        Spacer(Modifier.height(16.dp))
        Box(Modifier.width(200.dp).height(12.dp).block({ (0.5f + 0.5f * pulse.value) * 0.7f }, 6))
        Spacer(Modifier.height(78.dp))
        Box(Modifier.width(90.dp).height(14.dp).block({ (0.5f + 0.5f * pulse.value) * 0.8f }, 6))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(6) { i ->
                Box(Modifier.width(150.dp).aspectRatio(16f / 9f).block({ 0.35f + 0.5f * wave(pulse.value, i) }, 5))
            }
        }
    }
}

private fun wave(pulse: Float, i: Int): Float {
    val x = (pulse + i * 0.15f) % 1f
    return if (x < 0.5f) x * 2f else (1f - x) * 2f
}
