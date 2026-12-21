package com.maizll.leafcommunity.ui.video

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 短剧详情页的版式令牌，数值与 design-mockups/DramaKuaishou2.html 保持同源：
 * 188dp 弹幕区、16:9 视频、44dp 顶栏、22dp 弹幕开关、38dp 剧集条、44dp 评论输入框。
 */
internal object DramaDetailTokens {
    val Background = Color(0xFF1C1C1F)
    val Panel = Color(0xFF17181C)
    val Surface = Color(0xFF25252A)
    val Input = Color(0xFF2B2B30)
    val DanmuText = Color(0xFFF3F4F6)
    val DescText = Color(0xFFECEEF2)
    val SecondaryText = Color(0xFF9AA0AD)
    val HintText = Color(0xFF737780)

    val NavHeight = 48.dp
    val DanmuHeight = 188.dp
    const val VideoAspectRatio = 16f / 9f

    /** 弹幕最多 6 轨，也就是同时最多 6 条。 */
    const val DanmuLaneCount = 6
    val DanmuLaneHeight = 28.dp
    val DanmuTopPadding = 6.dp
    val DanmuLaneGap = 1.dp
    const val DanmuMaxChars = 60

    val ActionIconSize = 24.dp
    val InputHeight = 48.dp
    val SeriesHeight = 38.dp
}
