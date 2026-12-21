package com.maizll.leafcommunity.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.AppConfig

/**
 * 主题映射：让 Material3 官方组件直接使用项目的设计 token（颜色 / 字阶 / 圆角）。
 *
 * 目的：顶栏、底栏、Tab、chip、按钮、输入框等通用控件改用官方组件后，
 * 不再出现「默认紫灰 / 默认字阶 / 默认圆角」与项目视觉两套皮的问题。
 *
 * - 颜色：lightColorScheme / darkColorScheme 全部从 McmColors 读取（品牌可换、深色跟随）。
 * - 字阶：T20 / T15 / T14 / T12 映射到 M3 Typography 的 title / body / label 角色。
 * - 圆角：8 / 12 / 16 映射到 M3 Shapes。
 */

private fun mcmColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = McmColors.brand,
        onPrimary = McmColors.onBrand,
        primaryContainer = McmColors.brandSoft,
        onPrimaryContainer = McmColors.brandText,
        inversePrimary = McmColors.brandVivid,
        secondary = McmColors.text2,
        onSecondary = McmColors.bg,
        secondaryContainer = McmColors.bg3,
        onSecondaryContainer = McmColors.text,
        tertiary = McmColors.positive,
        onTertiary = McmColors.onBrand,
        tertiaryContainer = McmColors.bg3,
        onTertiaryContainer = McmColors.text,
        background = McmColors.bg,
        onBackground = McmColors.text,
        surface = McmColors.bg,
        onSurface = McmColors.text,
        surfaceVariant = McmColors.bg2,
        onSurfaceVariant = McmColors.text3,
        surfaceTint = McmColors.brand,
        inverseSurface = McmColors.text,
        inverseOnSurface = McmColors.bg,
        surfaceBright = McmColors.bg,
        surfaceDim = McmColors.bg2,
        surfaceContainerLowest = McmColors.bg,
        surfaceContainerLow = McmColors.bg,
        surfaceContainer = McmColors.bg,
        surfaceContainerHigh = McmColors.bg2,
        surfaceContainerHighest = McmColors.bg3,
        outline = McmColors.line2,
        outlineVariant = McmColors.line,
        error = McmColors.badgeV,
        onError = McmColors.onBrand,
        errorContainer = McmColors.brandSoft,
        onErrorContainer = McmColors.brandText,
    )
} else {
    lightColorScheme(
        primary = McmColors.brand,
        onPrimary = McmColors.onBrand,
        primaryContainer = McmColors.brandSoft,
        onPrimaryContainer = McmColors.brandText,
        inversePrimary = McmColors.brandVivid,
        secondary = McmColors.text2,
        onSecondary = McmColors.bg,
        secondaryContainer = McmColors.bg3,
        onSecondaryContainer = McmColors.text,
        tertiary = McmColors.positive,
        onTertiary = McmColors.onBrand,
        tertiaryContainer = McmColors.bg3,
        onTertiaryContainer = McmColors.text,
        background = McmColors.bg,
        onBackground = McmColors.text,
        surface = McmColors.bg,
        onSurface = McmColors.text,
        surfaceVariant = McmColors.bg2,
        onSurfaceVariant = McmColors.text3,
        surfaceTint = McmColors.brand,
        inverseSurface = McmColors.text,
        inverseOnSurface = McmColors.bg,
        surfaceBright = McmColors.bg,
        surfaceDim = McmColors.bg2,
        surfaceContainerLowest = McmColors.bg,
        surfaceContainerLow = McmColors.bg,
        surfaceContainer = McmColors.bg,
        surfaceContainerHigh = McmColors.bg2,
        surfaceContainerHighest = McmColors.bg3,
        outline = McmColors.line2,
        outlineVariant = McmColors.line,
        error = McmColors.badgeV,
        onError = McmColors.onBrand,
        errorContainer = McmColors.brandSoft,
        onErrorContainer = McmColors.brandText,
    )
}

/** M3 字阶角色 ← 项目四级字阶 T20 / T15 / T14 / T12（颜色跟随深浅色）。 */
private fun mcmTypography() = Typography(
    titleLarge = TextStyle(fontSize = McmFont.display, lineHeight = McmFont.displayLine, fontWeight = FontWeight.Bold, color = McmColors.text),
    titleMedium = TextStyle(fontSize = McmFont.noteTitle, lineHeight = McmFont.noteTitleLine, fontWeight = FontWeight.SemiBold, color = McmColors.text),
    titleSmall = TextStyle(fontSize = McmFont.body, lineHeight = McmFont.bodyLine22, fontWeight = FontWeight.SemiBold, color = McmColors.text),
    bodyLarge = TextStyle(fontSize = McmFont.noteTitle, lineHeight = McmFont.bodyLine22, fontWeight = FontWeight.Normal, color = McmColors.text),
    bodyMedium = TextStyle(fontSize = McmFont.body, lineHeight = McmFont.bodyLine22, fontWeight = FontWeight.Normal, color = McmColors.text2),
    bodySmall = TextStyle(fontSize = McmFont.caption, lineHeight = McmFont.captionLine, fontWeight = FontWeight.Normal, color = McmColors.text3),
    labelLarge = TextStyle(fontSize = McmFont.noteTitle, lineHeight = McmFont.noteTitleLine, fontWeight = FontWeight.SemiBold, color = McmColors.text),
    labelMedium = TextStyle(fontSize = McmFont.caption, lineHeight = McmFont.captionLine, fontWeight = FontWeight.Medium, color = McmColors.text2),
    labelSmall = TextStyle(fontSize = McmFont.caption, lineHeight = McmFont.captionLine, fontWeight = FontWeight.Medium, color = McmColors.text3),
)

/** M3 圆角角色 ← 项目圆角刻度（chip/图标底 8、卡片 12、白卡/弹层 16）。 */
private val McmShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun McmTheme(content: @Composable () -> Unit) {
    // 全局设计令牌：字号缩放（后台「App 字号缩放」× 系统字体缩放）
    val cfg by AppConfig.state.collectAsState()
    val base = LocalDensity.current
    val density = remember(base.density, base.fontScale, cfg.theme.fontScale) {
        Density(density = base.density, fontScale = base.fontScale * cfg.theme.fontScale)
    }
    // 每次组合都从 McmColors 读取（状态读取会订阅重组）：深色 / 换品牌色时官方组件一起变
    val dark = McmColors.dark
    val scheme = mcmColorScheme(dark)
    val typography = mcmTypography()
    CompositionLocalProvider(LocalDensity provides density) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = McmShapes,
            content = content,
        )
    }
}
