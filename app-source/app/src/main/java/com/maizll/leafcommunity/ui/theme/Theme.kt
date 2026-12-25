package com.maizll.leafcommunity.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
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
        onPrimaryContainer = McmColors.brandTextOnSoft,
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
        onErrorContainer = McmColors.brandTextOnSoft,
    )
} else {
    lightColorScheme(
        primary = McmColors.brand,
        onPrimary = McmColors.onBrand,
        primaryContainer = McmColors.brandSoft,
        onPrimaryContainer = McmColors.brandTextOnSoft,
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
        onErrorContainer = McmColors.brandTextOnSoft,
    )
}

/**
 * M3 字阶角色 ← 项目四级字阶 T20 / T15 / T14 / T12。
 *
 * 这里刻意不写字色：M3 组件（Tab / NavigationBarItem / FilterChip / TextField ...）会把
 * 当前状态色放进 LocalContentColor，再通过 `ProvideContentColorTextStyle` 合并字阶。
 * 若字阶里写死颜色，会盖住选中/未选的颜色动画，组件就取不到 ColorScheme 的角色色。
 * 根容器 Surface 与各面板 Surface 会提供正确的 onSurface / onBackground / contentColor，
 * 因此普通 Text 的默认颜色仍随深浅色切换。
 */
private fun mcmTypography() = Typography(
    titleLarge = TextStyle(fontSize = McmFont.display, lineHeight = McmFont.displayLine, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = McmFont.noteTitle, lineHeight = McmFont.noteTitleLine, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = McmFont.body, lineHeight = McmFont.bodyLine22, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = McmFont.noteTitle, lineHeight = McmFont.bodyLine22, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = McmFont.body, lineHeight = McmFont.bodyLine22, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = McmFont.caption, lineHeight = McmFont.captionLine, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = McmFont.noteTitle, lineHeight = McmFont.noteTitleLine, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = McmFont.caption, lineHeight = McmFont.captionLine, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = McmFont.caption, lineHeight = McmFont.captionLine, fontWeight = FontWeight.Medium),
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
    CompositionLocalProvider(
        LocalDensity provides density,
        // 字阶不再写死字色后，给根作用域一个与旧行为一致的默认内容色：
        // 未包 Surface/Scaffold 的自绘 Dialog 里，默认 Text 仍取 text 色而不是黑色。
        // M3 组件（Tab / NavigationBarItem / FilterChip / TextField ...）会各自用
        // LocalContentColor 覆盖它，所以选中/未选颜色动画不受影响。
        LocalContentColor provides McmColors.text,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = McmShapes,
            content = content,
        )
    }
}
