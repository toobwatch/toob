@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import watch.toob.tv.R
import androidx.compose.ui.res.stringResource
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import watch.toob.common.utils.QrEncoder
import watch.toob.tv.redesign.data.AccountRepository
import watch.toob.tv.redesign.data.SignInState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlin.math.ceil

private const val ACTIVATE_URL = "youtube.com/activate"

@Composable
fun SignInScreen(account: AccountRepository, onSuccess: () -> Unit, onSkip: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<SignInState>(SignInState.Loading) }

    BackHandler(onBack = onSkip)

    val current = state
    val qr = remember(current) { (current as? SignInState.Code)?.qrUrl?.let(QrEncoder::encode) }
    val typed = current is SignInState.Code && qr == null

    LaunchedEffect(attempt) {
        state = SignInState.Loading
        account.signIn()
            .catch {
                Log.e("SignIn", "Sign-in failed", it)
                state = SignInState.Failed("")
            }
            .collect {
                state = it
                if (it is SignInState.Success) onSuccess()
            }
    }

    Box(
        Modifier
            .fillMaxSize()
            .baked {
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFF2B0A0D),
                        1f to AppColors.Background,
                        center = androidx.compose.ui.geometry.Offset(size.width * (1500f / 1920f), size.height * (200f / 1080f)),
                        radius = size.width * (1600f / 1920f),
                    )
                )
            }
    ) {
        SpokenSignIn(state)
        Row(
            Modifier.fillMaxSize().padding(horizontal = 72.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.toob_signin_kicker).uppercase(),
                    color = AppColors.Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.staggerIn(100),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.toob_signin_title),
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.staggerIn(200),
                )
                if (typed) {
                    Spacer(Modifier.height(20.dp))
                    Step("1", stringResource(R.string.toob_phone_signin_step1), 440)
                    Spacer(Modifier.height(8.dp))
                    Step("2", stringResource(R.string.toob_phone_signin_step2), 540)
                } else if (current !is SignInState.Failed) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.toob_signin_body),
                        color = AppColors.TextSecondary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.staggerIn(320),
                    )
                    Spacer(Modifier.height(20.dp))
                    Step("1", stringResource(R.string.toob_signin_step1), 440)
                    Spacer(Modifier.height(8.dp))
                    Step("2", stringResource(R.string.toob_signin_step2), 540)
                    Spacer(Modifier.height(8.dp))
                    Step("3", stringResource(R.string.toob_signin_step3), 640)
                }
            }

            Column(Modifier.weight(1f).staggerIn(300, dy = 40f, durationMs = 700), horizontalAlignment = Alignment.CenterHorizontally) {
                when (current) {
                    SignInState.Loading, SignInState.Success -> CodeCard(code = null, url = ACTIVATE_URL, qr = null)
                    is SignInState.Code -> CodeCard(current.code, if (typed) ACTIVATE_URL else current.url, qr)
                    is SignInState.Failed -> ErrorCard()
                }
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val failed = state is SignInState.Failed
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(failed) {
                        delay(80)
                        runCatching { focus.requestFocus() }
                    }
                    if (failed) {
                        PillButton(stringResource(R.string.toob_retry), primary = true, modifier = Modifier.focusRequester(focus)) { attempt++ }
                        PillButton(stringResource(R.string.toob_later), primary = false) { onSkip() }
                    } else {
                        PillButton(stringResource(R.string.toob_later), primary = false, modifier = Modifier.focusRequester(focus)) { onSkip() }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpokenSignIn(state: SignInState) {
    if (!rememberScreenReader()) return
    val text = when (state) {
        SignInState.Loading, SignInState.Success -> stringResource(R.string.toob_signin_requesting)
        is SignInState.Code -> spokenText(state.url, state.code.toList().joinToString(" "))
        is SignInState.Failed -> spokenText(stringResource(R.string.toob_signin_failed), loadErrorText(R.string.toob_try_again_later))
    }
    Box(
        Modifier.size(1.dp).semantics {
            contentDescription = text
            liveRegion = LiveRegionMode.Polite
        }
    )
}

@Composable
private fun Step(number: String, text: String, delayMs: Int) {
    Row(Modifier.staggerIn(delayMs), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(22.dp).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(number, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
    }
}

@Composable
private fun CodeCard(code: String?, url: String, qr: Array<BooleanArray>?) {
    val pulse = rememberPulseState(1800)
    Column(
        Modifier
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .drawWithContent {
                drawContent()
                val line = ceil(1.dp.toPx())
                drawRoundRect(
                    Color.White.copy(alpha = 0.10f + 0.12f * pulse.value),
                    topLeft = Offset(line / 2f, line / 2f),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = CornerRadius(16.dp.toPx() - line / 2f),
                    style = Stroke(line),
                )
            }
            .padding(horizontal = 32.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (qr != null) {
            QrImage(qr, Modifier.size(128.dp).staggerIn(0, dy = 16f, durationMs = 450))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.toob_signin_scan), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(40.dp).height(1.dp).background(Color.White.copy(alpha = 0.18f)))
                Text(stringResource(R.string.toob_or), color = AppColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp))
                Box(Modifier.width(40.dp).height(1.dp).background(Color.White.copy(alpha = 0.18f)))
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(url, color = AppColors.TextSecondary, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        if (code == null) {
            Text("· · ·  · · ·  · · ·", color = Color.White.copy(alpha = 0.3f), fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        } else {
            val codeSize = minOf(if (qr != null) 34f else 40f, 300f / (code.length * 0.62f)).sp
            androidx.compose.runtime.key(code) {
                Row {
                    code.forEachIndexed { i, ch ->
                        Text(
                            ch.toString(),
                            color = Color.White,
                            fontSize = codeSize,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            softWrap = false,
                            modifier = Modifier.staggerIn(i * 70, dy = 22f, durationMs = 450),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        WaitingDots(stringResource(if (code != null) R.string.toob_signin_waiting else R.string.toob_signin_requesting))
    }
}

@Composable
internal fun QrImage(text: String, modifier: Modifier) {
    QrImage(remember(text) { QrEncoder.encode(text) } ?: return, modifier)
}

@Composable
private fun QrImage(matrix: Array<BooleanArray>, modifier: Modifier) {
    Box(
        modifier
            .background(Color.White, RoundedCornerShape(10.dp))
            .drawBehind {
                val n = matrix.size
                val quiet = 2
                val cell = size.minDimension / (n + quiet * 2)
                val origin = (size.minDimension - cell * n) / 2f
                for (y in 0 until n) {
                    val row = matrix[y]
                    var x = 0
                    while (x < n) {
                        if (!row[x]) { x++; continue }
                        var end = x
                        while (end + 1 < n && row[end + 1]) end++
                        drawRect(
                            Color(0xFF0B0B0F),
                            topLeft = androidx.compose.ui.geometry.Offset(origin + x * cell, origin + y * cell),
                            size = androidx.compose.ui.geometry.Size((end - x + 1) * cell + 0.5f, cell + 0.5f),
                        )
                        x = end + 1
                    }
                }
            }
    )
}

@Composable
private fun WaitingDots(label: String) {
    val t = rememberInfiniteTransition(label = "wait")
    val a by t.animateFloat(
        0.25f, 1f,
        infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "dot",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(8.dp).graphicsLayer { alpha = a }.background(AppColors.Accent, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, color = AppColors.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun ErrorCard() {
    Column(
        Modifier
            .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .border(1.dp, AppColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.toob_signin_failed), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            loadErrorText(R.string.toob_try_again_later),
            color = AppColors.TextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 3,
        )
    }
}

@Composable
fun PillButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.12f),
            contentColor = if (primary) Color.Black else Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
    ) {
        Box(Modifier.padding(horizontal = 20.dp).height(36.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
