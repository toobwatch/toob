@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text

internal class BarItem(val label: String, val icon: ImageVector?, val gapBefore: Boolean = false, val tip: Boolean = false)

@Composable
internal fun TopBar(items: List<BarItem>, selected: Int, focused: Int, solid: Boolean, dim: State<Float>, tipHidden: Boolean = false, away: Boolean = false) {
    val gone = animateFloatAsState(if (away && focused < 0) 1f else 0f, tween(380, easing = Smooth), label = "barAway")
    val grad = animateFloatAsState(if (solid || focused >= 0) 1f else 0f, tween(450), label = "barGrad")
    val enter = remember { Animatable(0f) }
    val intro = LocalIntro.current
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(800, easing = Smooth)) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .graphicsLayer {
                val d = if (focused >= 0) 0f else dim.value.coerceIn(0f, 1f)
                alpha = enter.value * (1f - 0.65f * d) * (1f - gone.value)
                translationY = -7.dp.toPx() * d - 24.dp.toPx() * gone.value - (1f - enter.value) * 15.dp.toPx()
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            }
    ) {
        Box(
            Modifier.fillMaxSize()
                .baked(key = "barShade", alpha = { grad.value }) { drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.88f), 1f to Color.Transparent)) }
        )
        BrandMark(Modifier.padding(start = BrandStart, top = BrandTop).graphicsLayer { alpha = if (intro.done) 1f else 0f })
        BarItems(items, selected, focused, tipHidden)
    }
}

@Composable
private fun BarItems(items: List<BarItem>, selected: Int, focused: Int, tipHidden: Boolean) {
    val pos = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val pillX = remember { Animatable(0f) }
    val pillW = remember { Animatable(0f) }
    val pillA = remember { Animatable(0f) }
    val indX = remember { Animatable(0f) }
    val f = pos[if (focused >= 0) focused else selected]
    val s = pos[selected]
    LaunchedEffect(focused, f) {
        if (f != null) {
            launch { pillX.animateTo(f.first, tween(450, easing = Smooth)) }
            launch { pillW.animateTo(f.second, tween(450, easing = Smooth)) }
        }
        launch { pillA.animateTo(if (focused >= 0) 1f else 0f, tween(300)) }
    }
    LaunchedEffect(selected, s) {
        if (s != null) indX.animateTo(s.first + s.second / 2f, tween(550, easing = Smooth))
    }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .padding(start = BarStart, end = BarEnd, top = BarRowTop)
                .fillMaxWidth()
                .height(BarRowHeight)
                .drawBehind {
                    val a = pillA.value
                    if (a > 0.01f && pillW.value > 0f) {
                        val r = CornerRadius(8.dp.toPx())
                        drawRoundRect(Color.White.copy(alpha = 0.17f * a), Offset(pillX.value, 0f), Size(pillW.value, size.height), r)
                        drawRoundRect(Color.White.copy(alpha = 0.28f * a), Offset(pillX.value, 0f), Size(pillW.value, size.height), r, style = Stroke(1.dp.toPx()))
                    }
                    if (s != null) {
                        val w = 22.dp.toPx()
                        drawRoundRect(
                            AppColors.Accent, Offset(indX.value - w / 2f, 34.dp.toPx()), Size(w, 2.5.dp.toPx()), CornerRadius(1.5.dp.toPx()),
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                if (item.gapBefore) Spacer(Modifier.weight(1f))
                BarItemView(item, selected = i == selected, focused = i == focused, modifier = Modifier.onGloballyPositioned {
                    pos[i] = it.positionInParent().x to it.size.width.toFloat()
                })
            }
        }
        val tipIdx = items.indexOfFirst { it.tip }
        val anchor = pos[tipIdx]
        if (tipIdx >= 0 && anchor != null) BarTip(items[tipIdx].label, anchor, visible = focused == tipIdx && !tipHidden)
    }
}

internal val BrandStart get() = if (narrowMargins) 38.dp else 44.dp
internal val BrandTop get() = if (narrowMargins) 6.dp else 12.dp
private val BarStart get() = if (narrowMargins) 152.dp else 165.dp
private val BarEnd get() = if (narrowMargins) 36.dp else 60.dp
private val BarRowTop = 15.dp
private val BarRowHeight = 30.dp

@Composable
private fun BarTip(label: String, anchor: Pair<Float, Float>, visible: Boolean) {
    val a = animateFloatAsState(if (visible) 1f else 0f, tween(250), label = "barTip")
    Text(
        label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
        modifier = Modifier
            .layout { m, c ->
                val p = m.measure(Constraints())
                layout(c.maxWidth, 0) {
                    val x = (BarStart.toPx() + anchor.first - 8.dp.toPx() - p.width).roundToInt()
                    val y = (BarRowTop + BarRowHeight / 2).roundToPx() - p.height / 2
                    p.placeWithLayer(x, y) {
                        alpha = a.value
                        translationX = 6.dp.toPx() * (1f - a.value)
                    }
                }
            }
            .background(Color(0xF5141418), RoundedCornerShape(6.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun BarItemView(item: BarItem, selected: Boolean, focused: Boolean, modifier: Modifier) {
    val f = animateFloatAsState(if (focused) 1f else 0f, tween(260, easing = Smooth), label = "barFocus")
    val sel = animateFloatAsState(if (selected) 1f else 0f, tween(380, easing = Smooth), label = "barSel")
    val sc = animateFloatAsState(if (focused) 1.07f else 1f, spring(0.6f, Spring.StiffnessMedium), label = "barScale")
    Box(
        modifier
            .height(30.dp)
            .graphicsLayer {
                scaleX = sc.value; scaleY = sc.value
                alpha = 0.58f + 0.42f * maxOf(f.value, sel.value)
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            }
            .padding(horizontal = if (narrowMargins) 14.dp else 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (item.icon != null) {
            Icon(item.icon, item.label, tint = Color.White, modifier = Modifier.size(17.dp))
        } else {
            Text(
                item.label, color = Color.White, fontSize = if (narrowMargins) 15.sp else 14.5.sp, letterSpacing = if (narrowMargins) 0.sp else TextUnit.Unspecified, fontFamily = if (narrowMargins) TightInter else null,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, softWrap = false,
            )
        }
    }
}

@Composable
internal fun ChipsBar(labels: List<String>, selected: Int, active: Boolean, dim: State<Float>) {
    Row(
        Modifier
            .padding(start = StartX, top = 59.dp)
            .graphicsLayer { alpha = 1f - 0.65f * dim.value.coerceIn(0f, 1f) },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEachIndexed { i, l -> Chip(l, selected = i == selected, focused = active && i == selected) }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, focused: Boolean) {
    val bg by animateColorAsState(
        when { focused -> Color.White; selected -> Color.White.copy(alpha = 0.22f); else -> Color.White.copy(alpha = 0.07f) },
        tween(260), label = "chipBg",
    )
    val fg by animateColorAsState(if (focused) Color.Black else if (selected) Color.White else Color(0xB3FFFFFF), tween(260), label = "chipFg")
    val s by animateFloatAsState(if (focused) 1.06f else 1f, tween(260, easing = Smooth), label = "chipS")
    Text(
        label, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
        modifier = Modifier
            .graphicsLayer { scaleX = s; scaleY = s }
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}
