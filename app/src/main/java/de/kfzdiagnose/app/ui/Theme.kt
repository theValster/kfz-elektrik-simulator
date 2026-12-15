package de.kfzdiagnose.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import de.kfzdiagnose.app.ThemeMode
import androidx.compose.ui.graphics.Color
import de.kfzdiagnose.core.procedure.Rating

object AppColors {
    val Plus = Color(0xFFD32F2F)
    val Ground = Color(0xFF37474F)
    val Control = Color(0xFFF9A825)
    val HighVoltage = Color(0xFF7B1FA2)
    val Clamp = Color(0xFFEF6C00)
    val MeterBody = Color(0xFFFFC107)
    val MeterDark = Color(0xFF263238)
    val Lcd = Color(0xFFC5D1B0)
    val LcdText = Color(0xFF1B2416)
    val Ok = Color(0xFF2E7D32)
    val Warn = Color(0xFFF57F17)
    val Fail = Color(0xFFC62828)
    val Invalid = Color(0xFF616161)

    fun of(r: Rating) = when (r) {
        Rating.OK -> Ok
        Rating.WARNING -> Warn
        Rating.FAIL -> Fail
        Rating.INVALID -> Invalid
    }
}

/** Farben für Schaltbild und Diagramm, je nach hellem oder dunklem Design. */
data class DrawColors(
    val dark: Boolean,
    val canvas: Color,
    val boxFill: Color,
    val boxStroke: Color,
    val boxText: Color,
    val boxSubText: Color,
    val pointFill: Color,
    val pointRing: Color,
    val groundWire: Color,
    val chartLine: Color,
    val chartAxis: Color,
    val chartText: Color,
    val probeBlack: Color,
)

private val LightDraw = DrawColors(
    dark = false, canvas = Color(0xFFF5F7FA), boxFill = Color(0xFFE3E8EE), boxStroke = Color(0xFF90A4AE),
    boxText = Color(0xFF37474F), boxSubText = Color(0xFF607D8B), pointFill = Color.White,
    pointRing = Color(0xFF263238), groundWire = Color(0xFF37474F), chartLine = Color(0xFF1565C0),
    chartAxis = Color(0xFFB0BEC5), chartText = Color(0xFF607D8B), probeBlack = Color.Black,
)

private val DarkDraw = DrawColors(
    dark = true, canvas = Color(0xFF1B2228), boxFill = Color(0xFF29333B), boxStroke = Color(0xFF546E7A),
    boxText = Color(0xFFE0E6EA), boxSubText = Color(0xFF9FB0BA), pointFill = Color(0xFF12171B),
    pointRing = Color(0xFFCFD8DC), groundWire = Color(0xFF90A4AE), chartLine = Color(0xFF64B5F6),
    chartAxis = Color(0xFF455A64), chartText = Color(0xFF9FB0BA), probeBlack = Color(0xFF000000),
)

val LocalDrawColors = staticCompositionLocalOf { LightDraw }

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = if (dark) darkColorScheme(primary = Color(0xFF90CAF9), secondary = Color(0xFFFFB74D))
    else lightColorScheme(primary = Color(0xFF1565C0), secondary = Color(0xFFEF6C00))
    CompositionLocalProvider(LocalDrawColors provides if (dark) DarkDraw else LightDraw) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
