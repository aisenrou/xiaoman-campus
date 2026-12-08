package com.xiaoman.campus.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

data class XPalette(
    val id: String,
    val name: String,
    val description: String,
    val pine: Color,
    val pineDeep: Color,
    val pineSoft: Color,
    val pineMist: Color,
    val wheat: Color,
    val wheatDeep: Color,
    val wheatSoft: Color,
    val cream: Color,
    val paper: Color,
    val surface: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val line: Color,
    val track: Color,
    val danger: Color,
    val dangerSoft: Color,
    val info: Color,
    val infoSoft: Color,
    val berry: Color,
    val berrySoft: Color,
    val morning: Color,
    val courseColors: List<Color>,
    val isDark: Boolean,
    val cardRadius: Dp
)

/** 一套 UI 风格，包含自己的浅色和深色版本。 */
data class XStyle(
    val id: String,
    val name: String,
    val description: String,
    val light: XPalette,
    val dark: XPalette
) {
    fun palette(isDark: Boolean): XPalette = if (isDark) dark else light
}

/* ---------------- 暖纸 ---------------- */

val WarmPalette = XPalette(
    id = "warm", name = "暖纸", description = "奶油纸感，木色和松绿，最贴近现在的小满",
    pine = Color(0xFF4F7A5B), pineDeep = Color(0xFF355943), pineSoft = Color(0xFFEAF1E8), pineMist = Color(0xFFDDE9DA),
    wheat = Color(0xFFD9A05B), wheatDeep = Color(0xFFB97F3C), wheatSoft = Color(0xFFF8EDDC),
    cream = Color(0xFFF6F3EB), paper = Color(0xFFFCFBF6), surface = Color(0xFFFFFEFA),
    ink = Color(0xFF2E332C), inkSecondary = Color(0xFF747A70), inkTertiary = Color(0xFFA2A79D),
    line = Color(0xFFE9E4D8), track = Color(0xFFEFEBE0),
    danger = Color(0xFFC25B4E), dangerSoft = Color(0xFFF9E7E2),
    info = Color(0xFF6C87A4), infoSoft = Color(0xFFE9EFF5),
    berry = Color(0xFF9C6A7A), berrySoft = Color(0xFFF3E8EC),
    morning = Color(0xFF6D8A6D),
    courseColors = listOf(
        Color(0xFF6E8F7A), Color(0xFFD9A05B), Color(0xFF7E93B0),
        Color(0xFFB07D6A), Color(0xFF9A8A6B), Color(0xFF8A769B),
        Color(0xFF5F8C8C), Color(0xFFC0847C), Color(0xFF8C9A6B)
    ),
    isDark = false, cardRadius = 22.dp
)

val WarmDarkPalette = XPalette(
    id = "warm", name = "暖纸 · 深色", description = "深绿底、暖金点缀，晚上看眼睛更舒服",
    pine = Color(0xFF7FB794), pineDeep = Color(0xFFD0E6D6), pineSoft = Color(0xFF26342B), pineMist = Color(0xFF2E4034),
    wheat = Color(0xFFD7AE70), wheatDeep = Color(0xFFF0D09A), wheatSoft = Color(0xFF3B3223),
    cream = Color(0xFF111511), paper = Color(0xFF171B16), surface = Color(0xFF1E231D),
    ink = Color(0xFFEDF2E9), inkSecondary = Color(0xFFA9B4A5), inkTertiary = Color(0xFF778372),
    line = Color(0xFF343D32), track = Color(0xFF2A3228),
    danger = Color(0xFFE18B7D), dangerSoft = Color(0xFF3A2724),
    info = Color(0xFF8FB1CC), infoSoft = Color(0xFF26323B),
    berry = Color(0xFFC39AB5), berrySoft = Color(0xFF352A31),
    morning = Color(0xFF8FAF98),
    courseColors = listOf(
        Color(0xFF7FB794), Color(0xFFD7AE70), Color(0xFF8FB1CC),
        Color(0xFFC99B8B), Color(0xFFB6A77F), Color(0xFFB59AC9),
        Color(0xFF79B3B3), Color(0xFFD6A09A), Color(0xFFA3B38A)
    ),
    isDark = true, cardRadius = 22.dp
)

/* ---------------- 清雾 ---------------- */

val MistPalette = XPalette(
    id = "mist", name = "清雾", description = "冷青和雾蓝，边角更利落，像清晨的图书馆",
    pine = Color(0xFF3B7378), pineDeep = Color(0xFF245457), pineSoft = Color(0xFFE2F0F1), pineMist = Color(0xFFD1E5E7),
    wheat = Color(0xFF5D88A8), wheatDeep = Color(0xFF406B8B), wheatSoft = Color(0xFFE7F1F8),
    cream = Color(0xFFF2F7F8), paper = Color(0xFFFBFDFD), surface = Color(0xFFFFFFFF),
    ink = Color(0xFF1F2D30), inkSecondary = Color(0xFF607174), inkTertiary = Color(0xFF94A4A7),
    line = Color(0xFFDCE7E9), track = Color(0xFFEAF1F2),
    danger = Color(0xFFC05C5C), dangerSoft = Color(0xFFF9E9E9),
    info = Color(0xFF4F7EA8), infoSoft = Color(0xFFE8F1F8),
    berry = Color(0xFF7C6E9E), berrySoft = Color(0xFFEFEBF7),
    morning = Color(0xFF6A9B9E),
    courseColors = listOf(
        Color(0xFF3B7378), Color(0xFF5D88A8), Color(0xFF7C6E9E),
        Color(0xFF5C8C7A), Color(0xFF8A7BA0), Color(0xFF4F7EA8),
        Color(0xFF6A9B9E), Color(0xFF9A7F8E), Color(0xFF6E8FA8)
    ),
    isDark = false, cardRadius = 16.dp
)

val MistDarkPalette = XPalette(
    id = "mist", name = "清雾 · 深色", description = "深海青与雾蓝，安静的夜色",
    pine = Color(0xFF86C7CC), pineDeep = Color(0xFFD3EFF1), pineSoft = Color(0xFF1E3236), pineMist = Color(0xFF274146),
    wheat = Color(0xFF8FBBD8), wheatDeep = Color(0xFFCBE5F5), wheatSoft = Color(0xFF24343F),
    cream = Color(0xFF0E1417), paper = Color(0xFF141C20), surface = Color(0xFF1A2327),
    ink = Color(0xFFE7F0F2), inkSecondary = Color(0xFFA3B5B9), inkTertiary = Color(0xFF74898D),
    line = Color(0xFF2C3A3E), track = Color(0xFF243034),
    danger = Color(0xFFE08C8C), dangerSoft = Color(0xFF3A2727),
    info = Color(0xFF8FC3E8), infoSoft = Color(0xFF20303B),
    berry = Color(0xFFC2A6D6), berrySoft = Color(0xFF322A3A),
    morning = Color(0xFF8CC4C7),
    courseColors = listOf(
        Color(0xFF86C7CC), Color(0xFF8FBBD8), Color(0xFFC2A6D6),
        Color(0xFF8FC7B3), Color(0xFFB7A6CE), Color(0xFF8FC3E8),
        Color(0xFF7FD0D3), Color(0xFFD0A9B8), Color(0xFF9FC4E0)
    ),
    isDark = true, cardRadius = 16.dp
)

/* ---------------- 墨色 ---------------- */

val InkPalette = XPalette(
    id = "night", name = "墨色", description = "黑白灰与一点青，安静克制，信息更清楚",
    pine = Color(0xFF4B5C55), pineDeep = Color(0xFF2F3C36), pineSoft = Color(0xFFE9EDEA), pineMist = Color(0xFFDCE3DF),
    wheat = Color(0xFF8A7A62), wheatDeep = Color(0xFF6B5C46), wheatSoft = Color(0xFFF2EEE6),
    cream = Color(0xFFF4F4F1), paper = Color(0xFFFBFBF9), surface = Color(0xFFFFFFFF),
    ink = Color(0xFF222524), inkSecondary = Color(0xFF6C716E), inkTertiary = Color(0xFF9EA3A0),
    line = Color(0xFFE3E4DF), track = Color(0xFFECEDE8),
    danger = Color(0xFFB45A50), dangerSoft = Color(0xFFF6E8E6),
    info = Color(0xFF5D7484), infoSoft = Color(0xFFE9EEF1),
    berry = Color(0xFF7C6572), berrySoft = Color(0xFFF0EAED),
    morning = Color(0xFF6F8078),
    courseColors = listOf(
        Color(0xFF5F7269), Color(0xFF8A7A62), Color(0xFF6E8190),
        Color(0xFF9A7468), Color(0xFF7F7A6B), Color(0xFF7A7086),
        Color(0xFF5F7F80), Color(0xFF9A7773), Color(0xFF7D8568)
    ),
    isDark = false, cardRadius = 12.dp
)

val InkDarkPalette = XPalette(
    id = "night", name = "墨色 · 深色", description = "近黑纸面与青灰文字，克制但不冷",
    pine = Color(0xFFA9C0B4), pineDeep = Color(0xFFDCE9E1), pineSoft = Color(0xFF232B27), pineMist = Color(0xFF2B352F),
    wheat = Color(0xFFC7B08B), wheatDeep = Color(0xFFE7D6B8), wheatSoft = Color(0xFF332D24),
    cream = Color(0xFF0C0D0C), paper = Color(0xFF131514), surface = Color(0xFF1A1D1B),
    ink = Color(0xFFF0F2EF), inkSecondary = Color(0xFFA9B0AB), inkTertiary = Color(0xFF7A827C),
    line = Color(0xFF2C302D), track = Color(0xFF242825),
    danger = Color(0xFFD99A90), dangerSoft = Color(0xFF352624),
    info = Color(0xFF9BB4C4), infoSoft = Color(0xFF232D33),
    berry = Color(0xFFC4AAB8), berrySoft = Color(0xFF322A2F),
    morning = Color(0xFF9BB3A5),
    courseColors = listOf(
        Color(0xFFA9C0B4), Color(0xFFC7B08B), Color(0xFF9BB4C4),
        Color(0xFFC09B90), Color(0xFFB5AE93), Color(0xFFB3A6C2),
        Color(0xFF93B8B8), Color(0xFFC9A8A4), Color(0xFFAAB694)
    ),
    isDark = true, cardRadius = 12.dp
)

val styles = listOf(
    XStyle("warm", "暖纸", WarmPalette.description, WarmPalette, WarmDarkPalette),
    XStyle("mist", "清雾", MistPalette.description, MistPalette, MistDarkPalette),
    XStyle("night", "墨色", InkPalette.description, InkPalette, InkDarkPalette)
)

/** 兼容旧代码：默认取三套风格的浅色版本。 */
val palettes = styles.map { it.light }

object XColor {
    private var palette by mutableStateOf(WarmPalette)
    private var style by mutableStateOf(styles.first())
    private var dark by mutableStateOf(false)

    var currentTheme by mutableStateOf("warm")
        private set

    fun applyTheme(id: String, darkMode: Boolean = false) {
        val target = styles.firstOrNull { it.id == id } ?: styles.first()
        currentTheme = target.id
        style = target
        dark = darkMode
        palette = target.palette(darkMode)
    }

    fun paletteOf(id: String, darkMode: Boolean): XPalette =
        (styles.firstOrNull { it.id == id } ?: styles.first()).palette(darkMode)

    val styleName get() = style.name
    val Pine get() = palette.pine
    val PineDeep get() = palette.pineDeep
    val PineSoft get() = palette.pineSoft
    val PineMist get() = palette.pineMist
    val Wheat get() = palette.wheat
    val WheatDeep get() = palette.wheatDeep
    val WheatSoft get() = palette.wheatSoft
    val Cream get() = palette.cream
    val Paper get() = palette.paper
    val Surface get() = palette.surface
    val Ink get() = palette.ink
    val InkSecondary get() = palette.inkSecondary
    val InkTertiary get() = palette.inkTertiary
    val Line get() = palette.line
    val Track get() = palette.track
    val Danger get() = palette.danger
    val DangerSoft get() = palette.dangerSoft
    val Info get() = palette.info
    val InfoSoft get() = palette.infoSoft
    val Berry get() = palette.berry
    val BerrySoft get() = palette.berrySoft
    val Morning get() = palette.morning
    val courseColors get() = palette.courseColors
    val isDark get() = dark
    val cardRadius get() = palette.cardRadius
    val currentPalette get() = palette
}

private val XTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun XiaomanTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    val dark = XColor.isDark
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
        }
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = XColor.Pine,
            onPrimary = Color(0xFF102015),
            primaryContainer = XColor.PineSoft,
            onPrimaryContainer = XColor.PineDeep,
            secondary = XColor.Wheat,
            onSecondary = Color(0xFF20180C),
            secondaryContainer = XColor.WheatSoft,
            onSecondaryContainer = XColor.WheatDeep,
            tertiary = XColor.Info,
            background = XColor.Cream,
            onBackground = XColor.Ink,
            surface = XColor.Surface,
            onSurface = XColor.Ink,
            surfaceVariant = XColor.Paper,
            onSurfaceVariant = XColor.InkSecondary,
            outline = XColor.Line,
            outlineVariant = XColor.Track,
            error = XColor.Danger,
            errorContainer = XColor.DangerSoft,
            onErrorContainer = XColor.Danger
        )
    } else {
        lightColorScheme(
            primary = XColor.Pine,
            onPrimary = Color.White,
            primaryContainer = XColor.PineSoft,
            onPrimaryContainer = XColor.PineDeep,
            secondary = XColor.Wheat,
            onSecondary = Color.White,
            secondaryContainer = XColor.WheatSoft,
            onSecondaryContainer = XColor.WheatDeep,
            tertiary = XColor.Info,
            background = XColor.Cream,
            onBackground = XColor.Ink,
            surface = XColor.Surface,
            onSurface = XColor.Ink,
            surfaceVariant = XColor.Paper,
            onSurfaceVariant = XColor.InkSecondary,
            outline = XColor.Line,
            outlineVariant = XColor.Track,
            error = XColor.Danger,
            errorContainer = XColor.DangerSoft,
            onErrorContainer = XColor.Danger
        )
    }
    val radius = XColor.cardRadius
    MaterialTheme(
        colorScheme = scheme,
        typography = XTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(radius - 6.dp),
            large = RoundedCornerShape(radius),
            extraLarge = RoundedCornerShape(radius + 6.dp)
        ),
        content = content
    )
}
