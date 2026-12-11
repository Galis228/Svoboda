package com.quit.app

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils

class Accent(val hue: Float, val sat: Float, val ru: String, val uk: String)

val ACCENTS = listOf(
    Accent(145f, 0.45f, "Обои", "Шпалери"),
    Accent(145f, 0.45f, "Зелёный", "Зелений"),
    Accent(178f, 0.55f, "Бирюзовый", "Бірюзовий"),
    Accent(215f, 0.60f, "Синий", "Синій"),
    Accent(265f, 0.45f, "Фиолетовый", "Фіолетовий"),
    Accent(330f, 0.50f, "Розовый", "Рожевий"),
    Accent(28f, 0.70f, "Оранжевый", "Помаранчевий"),
)

val dynamicAvailable get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

fun accentOf(i: Int): Accent = if (i == 0) ACCENTS[1] else ACCENTS.getOrElse(i) { ACCENTS[1] }

private fun hsl(h: Float, s: Float, l: Float): Color {
    val hh = ((h % 360f) + 360f) % 360f
    return Color(ColorUtils.HSLToColor(floatArrayOf(hh, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))
}

fun schemeFrom(a: Accent, dark: Boolean): ColorScheme {
    val h = a.hue; val s = a.sat; val th = h + 60f
    return if (!dark) lightColorScheme(
        primary = hsl(h, s, 0.33f), onPrimary = Color.White,
        primaryContainer = hsl(h, s * 0.9f, 0.87f), onPrimaryContainer = hsl(h, s, 0.11f),
        secondary = hsl(h, s * 0.3f, 0.36f), onSecondary = Color.White,
        secondaryContainer = hsl(h, s * 0.4f, 0.88f), onSecondaryContainer = hsl(h, s * 0.3f, 0.12f),
        tertiary = hsl(th, s * 0.5f, 0.36f), onTertiary = Color.White,
        tertiaryContainer = hsl(th, s * 0.6f, 0.88f), onTertiaryContainer = hsl(th, s * 0.5f, 0.12f),
        background = hsl(h, 0.25f, 0.975f), onBackground = hsl(h, 0.1f, 0.1f),
        surface = hsl(h, 0.25f, 0.975f), onSurface = hsl(h, 0.1f, 0.1f),
        surfaceVariant = hsl(h, 0.15f, 0.88f), onSurfaceVariant = hsl(h, 0.08f, 0.28f),
        outline = hsl(h, 0.06f, 0.48f), outlineVariant = hsl(h, 0.1f, 0.78f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = hsl(h, 0.2f, 0.955f),
        surfaceContainer = hsl(h, 0.18f, 0.935f),
        surfaceContainerHigh = hsl(h, 0.16f, 0.915f),
        surfaceContainerHighest = hsl(h, 0.14f, 0.895f),
        inverseSurface = hsl(h, 0.08f, 0.19f), inverseOnSurface = hsl(h, 0.2f, 0.94f), inversePrimary = hsl(h, s * 0.7f, 0.75f),
    ) else darkColorScheme(
        primary = hsl(h, s * 0.7f, 0.75f), onPrimary = hsl(h, s, 0.17f),
        primaryContainer = hsl(h, s * 0.8f, 0.25f), onPrimaryContainer = hsl(h, s * 0.8f, 0.88f),
        secondary = hsl(h, s * 0.3f, 0.76f), onSecondary = hsl(h, s * 0.3f, 0.18f),
        secondaryContainer = hsl(h, s * 0.3f, 0.27f), onSecondaryContainer = hsl(h, s * 0.4f, 0.88f),
        tertiary = hsl(th, s * 0.5f, 0.76f), onTertiary = hsl(th, s * 0.5f, 0.18f),
        tertiaryContainer = hsl(th, s * 0.5f, 0.27f), onTertiaryContainer = hsl(th, s * 0.6f, 0.88f),
        background = hsl(h, 0.12f, 0.065f), onBackground = hsl(h, 0.12f, 0.89f),
        surface = hsl(h, 0.12f, 0.065f), onSurface = hsl(h, 0.12f, 0.89f),
        surfaceVariant = hsl(h, 0.1f, 0.27f), onSurfaceVariant = hsl(h, 0.1f, 0.78f),
        outline = hsl(h, 0.06f, 0.56f), outlineVariant = hsl(h, 0.08f, 0.27f),
        surfaceContainerLowest = hsl(h, 0.12f, 0.045f),
        surfaceContainerLow = hsl(h, 0.1f, 0.095f),
        surfaceContainer = hsl(h, 0.1f, 0.115f),
        surfaceContainerHigh = hsl(h, 0.09f, 0.155f),
        surfaceContainerHighest = hsl(h, 0.08f, 0.195f),
        inverseSurface = hsl(h, 0.12f, 0.89f), inverseOnSurface = hsl(h, 0.08f, 0.19f), inversePrimary = hsl(h, s, 0.33f),
    )
}

@Composable
fun AppTheme(d: AppData, dark: Boolean, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scheme = if (d.accent == 0 && dynamicAvailable) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else schemeFrom(accentOf(d.accent), dark)
    val final = if (d.theme == 3) scheme.copy(
        background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0B0B0B), surfaceContainer = Color(0xFF111111),
        surfaceContainerHigh = Color(0xFF181818), surfaceContainerHighest = Color(0xFF222222),
    ) else scheme
    MaterialTheme(colorScheme = final, content = content)
}
