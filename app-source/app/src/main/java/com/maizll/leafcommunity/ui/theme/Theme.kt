package com.maizll.leafcommunity.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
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
import com.maizll.leafcommunity.data.AppConfig

/**
 * MaterialTheme 映射：所有色槽都从 McmColors 取值，
 * primary 跟随品牌红 #FF2442（品牌改一次，Material 组件一起变）。
 * surfaceContainer* 显式钉成 bg / bg2，避免 Material3 默认的紫灰底色漏进小红书风界面。
 */
private val McmColorScheme = lightColorScheme(
    primary = McmColors.brand,
    onPrimary = McmColors.bg,
    primaryContainer = McmColors.brandSoft,
    onPrimaryContainer = McmColors.brandPress,

    secondary = McmColors.accentBlue,
    onSecondary = McmColors.bg,
    secondaryContainer = McmColors.bg2,
    onSecondaryContainer = McmColors.text,

    tertiary = McmColors.accentGreen,
    onTertiary = McmColors.bg,
    tertiaryContainer = McmColors.bg2,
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
    inversePrimary = McmColors.brandVivid,

    surfaceBright = McmColors.bg,
    surfaceDim = McmColors.bg2,
    surfaceContainerLowest = McmColors.bg,
    surfaceContainerLow = McmColors.bg,
    surfaceContainer = McmColors.bg,
    surfaceContainerHigh = McmColors.bg2,
    surfaceContainerHighest = McmColors.bg2,

    outline = McmColors.line,
    outlineVariant = McmColors.line2,

    error = McmColors.badgeV,
    onError = McmColors.bg,
    errorContainer = McmColors.brandSoft,
    onErrorContainer = McmColors.brandPress,
)

private val McmTypography = Typography(
    titleLarge = TextStyle(fontSize = McmFont.f20, lineHeight = McmFont.f22 * 1.4f, fontWeight = FontWeight.Bold, color = McmColors.text),
    titleMedium = TextStyle(fontSize = McmFont.f16, lineHeight = McmFont.f16 * 1.5f, fontWeight = FontWeight.SemiBold, color = McmColors.text),
    titleSmall = TextStyle(fontSize = McmFont.f15, lineHeight = McmFont.f15 * 1.5f, fontWeight = FontWeight.SemiBold, color = McmColors.text),
    bodyLarge = TextStyle(fontSize = McmFont.f15, lineHeight = McmFont.f15 * 1.55f, color = McmColors.text),
    bodyMedium = TextStyle(fontSize = McmFont.f14, lineHeight = McmFont.f14 * 1.55f, color = McmColors.text2),
    bodySmall = TextStyle(fontSize = McmFont.f13, lineHeight = McmFont.f13 * 1.5f, color = McmColors.text3),
    labelLarge = TextStyle(fontSize = McmFont.f14, lineHeight = McmFont.f14 * 1.4f, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = McmFont.f11, lineHeight = McmFont.f12 * 1.4f, color = McmColors.text4),
)

@Composable
fun McmTheme(content: @Composable () -> Unit) {
    // 全局设计令牌：字号缩放（后台「App 字号缩放」× 系统字体缩放）
    val cfg by AppConfig.state.collectAsState()
    val base = LocalDensity.current
    val density = remember(base.density, base.fontScale, cfg.theme.fontScale) {
        Density(density = base.density, fontScale = base.fontScale * cfg.theme.fontScale)
    }
    CompositionLocalProvider(LocalDensity provides density) {
        MaterialTheme(
            colorScheme = McmColorScheme,
            typography = McmTypography,
            content = content,
        )
    }
}
