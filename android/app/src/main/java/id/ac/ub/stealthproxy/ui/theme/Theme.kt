package id.ac.ub.stealthproxy.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class StatusColors(
    val active: Color,
    val connecting: Color,
    val error: Color,
    val direct: Color
)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(
        active = EmeraldSuccess,
        connecting = AmberConnecting,
        error = CoralError,
        direct = ElectricCyan
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = OnElectricCyanContainer,
    secondary = CampusGold,
    onSecondary = MidnightNavy,
    secondaryContainer = CampusGoldDarkContainer,
    onSecondaryContainer = CampusGold,
    tertiary = EmeraldSuccess,
    onTertiary = MidnightNavy,
    background = MidnightNavy,
    onBackground = DarkOnSurface,
    surface = SlateSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerHigh = SlateSurfaceElevated,
    outline = DarkOutline,
    error = CoralError,
    onError = PureWhite,
    errorContainer = CoralErrorDarkContainer,
    onErrorContainer = CoralErrorLightContainer
)

private val LightColorScheme = lightColorScheme(
    primary = DeepCyan,
    onPrimary = PureWhite,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = UbNavy,
    secondary = CampusGold,
    onSecondary = MidnightNavy,
    secondaryContainer = CampusGoldLightContainer,
    onSecondaryContainer = MidnightNavy,
    tertiary = EmeraldSuccess,
    onTertiary = PureWhite,
    background = CrispWhite,
    onBackground = LightOnSurface,
    surface = PureWhite,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerHigh = LightSurfaceVariant,
    outline = LightOutline,
    error = CoralError,
    onError = PureWhite,
    errorContainer = CoralErrorLightContainer,
    onErrorContainer = CoralErrorDarkContainer
)

@Composable
fun UBStealthProxyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = StatusColors(
        active = EmeraldSuccess,
        connecting = AmberConnecting,
        error = CoralError,
        direct = if (darkTheme) ElectricCyan else DeepCyan
    )

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UBStealthTypography,
            content = content
        )
    }
}
