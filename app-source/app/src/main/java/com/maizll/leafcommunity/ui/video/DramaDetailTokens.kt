package com.maizll.leafcommunity.ui.video

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors

/**
 * 短剧详情页的版式与颜色令牌。
 *
 * 颜色全部从 [McmColors] 语义令牌派生，随 App 的浅色 / 深色主题切换（不再写死深色）：
 *  - 页面底 = bg2，卡片 / 面板 = bg，输入框 / 次级块 = bg3，文字 = text / text3 / text4，描边 = line2；
 *  - 只有叠加在视频画面上的弹幕文字用固定白色 [DanmuText]，以及视频上的控件用 [McmColors.onCover] /
 *    [McmColors.coverBadgeScrim]，保证在任何主题下都清晰。
 */
internal object DramaDetailTokens {
    val Background: Color get() = McmColors.bg2
    val Panel: Color get() = McmColors.bg
    val Surface: Color get() = McmColors.bg
    val Input: Color get() = McmColors.bg3

    /** 弹幕叠在视频画面上，始终用白色（带阴影），不随主题变化。 */
    val DanmuText = Color(0xFFF3F4F6)
    val DescText: Color get() = McmColors.text
    val SecondaryText: Color get() = McmColors.text3
    val HintText: Color get() = McmColors.text4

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

    /** 视频区弹幕叠层高度（覆盖在视频顶部，不再单独占 188dp 空白块）。 */
    val DanmuOverlayHeight = 112.dp
    /** 右侧竖向操作栏宽度（头像 + 关注 + 点赞/评论/收藏/分享）。 */
    val ActionBarWidth = 64.dp
}
