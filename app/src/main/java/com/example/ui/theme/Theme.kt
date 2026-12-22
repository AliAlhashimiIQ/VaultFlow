package com.example.ui.theme

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LocalVault = staticCompositionLocalOf { Glaze.LAPIS.colors(false) }
val LocalReduceMotion = staticCompositionLocalOf { false }

object Vault {
    val colors: VaultColors @Composable get() = LocalVault.current
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

/** White status icons over the coloured field, ink ones over a light page. Called once per screen change. */
@Composable
fun SystemBars(onField: Boolean) {
    val dark = Vault.colors.isDark
    val activity = LocalContext.current as? ComponentActivity
    LaunchedEffect(dark, onField) {
        val clear = Color.Transparent.toArgb()
        activity?.enableEdgeToEdge(
            statusBarStyle = if (dark || onField) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
            navigationBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        )
    }
}

@Composable
fun VaultTheme(themeMode: String = "SYSTEM", glaze: Glaze = Glaze.LAPIS, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val c = remember(glaze, dark) { glaze.colors(dark) }
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent, onPrimary = if (dark) c.ground else Color.White,
        primaryContainer = c.action, onPrimaryContainer = c.onAction,
        secondary = c.accent, onSecondary = if (dark) c.ground else Color.White,
        secondaryContainer = c.raised, onSecondaryContainer = c.ink,
        tertiary = c.moneyIn, onTertiary = if (dark) c.ground else Color.White,
        background = c.ground, onBackground = c.ink,
        surface = c.ground, onSurface = c.ink, surfaceVariant = c.raised, onSurfaceVariant = c.muted,
        surfaceTint = c.accent, surfaceBright = c.surface, surfaceDim = c.ground,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.raised,
        inverseSurface = c.ink, inverseOnSurface = c.ground, inversePrimary = c.action,
        outline = c.line, outlineVariant = c.line,
        error = c.over, onError = if (dark) c.ground else Color.White
    )
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(LocalVault provides c, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme, typography = VaultTypography, shapes = shapes, content = content)
    }
}
