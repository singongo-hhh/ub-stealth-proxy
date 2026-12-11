package id.ac.ub.stealthproxy.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val WarmPeachColorScheme = lightColorScheme(
    primary = VibrantOrange,
    onPrimary = CardWhite,
    primaryContainer = SoftOrangeTint,
    onPrimaryContainer = DeepOrange,
    secondary = CharcoalDark,
    onSecondary = CardWhite,
    secondaryContainer = WarmPeachMid,
    onSecondaryContainer = WarmInk,
    tertiary = EmeraldOk,
    onTertiary = CardWhite,
    tertiaryContainer = EmeraldBg,
    onTertiaryContainer = EmeraldOk,
    background = WarmAppBg,
    onBackground = WarmInk,
    surface = CardWhite,
    onSurface = WarmInk,
    surfaceVariant = SoftOrangeTint,
    onSurfaceVariant = WarmMuted,
    surfaceContainerHigh = CardWhite,
    outline = CardBorder,
    outlineVariant = CardBorder,
    error = CrimsonErr,
    onError = CardWhite,
    errorContainer = CrimsonBg,
    onErrorContainer = CrimsonErr
)

fun Modifier.warmPeachBackground(): Modifier = this.background(
    brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to WarmPeachTop,
            0.38f to WarmPeachMid,
            0.78f to WarmAppBg,
            1.0f to WarmAppBg
        )
    )
)

@Composable
fun UBStealthProxyTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = true
            insetsController.isAppearanceLightNavigationBars = true
        }
    }

    MaterialTheme(
        colorScheme = WarmPeachColorScheme,
        typography = UBStealthTypography,
        content = content
    )
}
