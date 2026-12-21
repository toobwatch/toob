@file:OptIn(ExperimentalTvMaterial3Api::class)

package watch.toob.tv.redesign.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import watch.toob.tv.R
import watch.toob.common.utils.QrEncoder
import kotlin.math.floor
import kotlin.math.roundToInt

internal object SupportLink {
    const val URL = "https://ko-fi.com/toobwatch"
    const val LABEL = "ko-fi.com/toobwatch"
    const val CUP = "M5 9h11v6a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4zM16 10h1.5a2.5 2.5 0 0 1 0 5H16M8.5 3v2M12 3v2"
    const val PHONE = "M9.5 2.5h5a2.5 2.5 0 0 1 2.5 2.5v14a2.5 2.5 0 0 1 -2.5 2.5h-5a2.5 2.5 0 0 1 -2.5 -2.5v-14a2.5 2.5 0 0 1 2.5 -2.5zM11 18.5h2"
    val COLOR = Color(0xFFB45309)
}

internal fun lineIcon(path: String, fillAlpha: Float, strokeWidth: Float): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = if (fillAlpha > 0f) SolidColor(Color.White.copy(alpha = fillAlpha)) else null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()

internal val CupIcon: ImageVector by lazy { lineIcon(SupportLink.CUP, 0.18f, 2.2f) }

private val PhoneIcon: ImageVector by lazy { lineIcon(SupportLink.PHONE, 0f, 2.2f) }

@Composable
internal fun SupportOverlay(open: Boolean) {
    val p = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) {
            shown = true
            p.animateTo(1f, tween(220, easing = Smooth))
        } else if (shown) {
            p.animateTo(0f, tween(180, easing = Smooth))
            shown = false
        }
    }
    if (!shown) return
    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xB3020205), alpha = p.value) }) {
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 100.dp)
                .graphicsLayer {
                    val v = p.value
                    alpha = v
                    translationY = 12.dp.toPx() * (1f - v)
                    val s = 0.97f + 0.03f * v
                    scaleX = s
                    scaleY = s
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .width(660.dp)
                .height(IntrinsicSize.Min)
                .background(Color(0xFA0E0E12), RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                .padding(start = 34.dp, end = 34.dp, top = 30.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(36.dp),
        ) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Text(
                    stringResource(R.string.toob_support_kicker).uppercase(),
                    color = AppColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp,
                )
                Text(
                    stringResource(R.string.toob_support_title),
                    color = Color.White, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp,
                    modifier = Modifier.padding(top = 5.dp),
                )
                Text(
                    stringResource(R.string.toob_support_body),
                    color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 10.dp),
                )
                Text(
                    SupportLink.LABEL,
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp,
                    modifier = Modifier.padding(top = 15.dp),
                )
                Spacer(Modifier.weight(1f).heightIn(min = 18.dp))
                Box(
                    Modifier.size(150.dp, 42.dp).background(Color.White, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.toob_support_close), color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(R.string.toob_support_back_hint),
                    color = Color.White.copy(alpha = 0.4f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 11.dp),
                )
            }
            Column(Modifier.width(222.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                QrCard(SupportLink.URL, Modifier.size(222.dp))
                Row(Modifier.padding(top = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(PhoneIcon, null, Modifier.size(16.dp), alpha = 0.64f)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        stringResource(R.string.toob_support_scan),
                        color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun QrCard(text: String, modifier: Modifier) {
    val matrix = remember(text) { QrEncoder.encode(text) }
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .drawBehind {
                val m = matrix ?: return@drawBehind
                val n = m.size
                val cell = floor(size.minDimension / (n + 8)).coerceAtLeast(1f)
                val ox = ((size.width - cell * n) / 2f).roundToInt().toFloat()
                val oy = ((size.height - cell * n) / 2f).roundToInt().toFloat()
                for (y in 0 until n) {
                    val row = m[y]
                    var x = 0
                    while (x < n) {
                        if (!row[x]) {
                            x++
                            continue
                        }
                        var end = x
                        while (end + 1 < n && row[end + 1]) end++
                        drawRect(Color.Black, Offset(ox + x * cell, oy + y * cell), Size((end - x + 1) * cell, cell))
                        x = end + 1
                    }
                }
            }
    )
}
