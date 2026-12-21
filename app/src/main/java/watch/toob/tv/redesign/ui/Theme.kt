package watch.toob.tv.redesign.ui

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import watch.toob.tv.R

object AppColors {
    val Background = Color(0xFF050505)
    val Surface = Color(0xFF1A1A1A)
    val SurfaceRaised = Color(0xFF242424)
    val Accent = Color(0xFFE50914)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFAAAAAA)
    val TextTertiary = Color(0xFF8A8A8A)
    val Badge = Color(0xB3000000)
}

@OptIn(ExperimentalTextApi::class)
val InterFamily: FontFamily = if (Build.VERSION.SDK_INT >= 26) {
    FontFamily(
        listOf(400, 500, 600, 700, 800, 900).map { w ->
            Font(R.font.inter_variable, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
        }
    )
} else {
    FontFamily(Font(R.font.inter_variable))
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = AppColors.Accent,
            background = AppColors.Background,
            surface = AppColors.Surface,
            onSurface = AppColors.TextPrimary,
            onBackground = AppColors.TextPrimary,
        ),
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = InterFamily, textDirection = TextDirection.Content, textAlign = TextAlign.Left),
        ) {
            content()
        }
    }
}

object Brand {
    const val WORDMARK = "Toob"

    const val LOGO_TYPE_ONLY = false
}
