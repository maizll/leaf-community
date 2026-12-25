package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmSize

/**
 * 全局正文内容宽度容器（统一页面版心）。
 *
 * 规则（与全站布局规范一致）：
 * - 外层 `fillMaxWidth` 占满可用宽度并按顶部居中；内层 `widthIn(max = contentMaxWidth).fillMaxWidth()`：
 *   窄屏（手机竖屏）自动贴合屏幕，宽屏（平板 / 折叠屏横屏）内容宽度卡在 [McmSize.contentMaxWidth]（840dp）并居中；
 * - 只约束「页面正文内容」：顶栏、底部导航栏、视频播放器、全屏 Dialog 在容器之外（Scaffold 的 topBar/bottomBar、
 *   独立 Dialog 窗口，或页面对 [fullBleed] 页面整体 opt-out），不会被限宽；
 * - 默认不额外加水平 padding：各页面已有自己的 `McmSpace.gutter` / `McmProfile.gutter` 等设计边距，
 *   避免 16+16 双倍边距；没有自带边距的页面可传 `horizontalPadding = McmSpace.gutter`；
 * - [fullBleed] = true 时完全退出限宽，页面仍按屏幕铺满（短视频、短剧、视频频道、我的页沉浸头部等）。
 *
 * 用法：
 * ```
 * McmContentContainer(modifier = Modifier.fillMaxSize()) {
 *     PageBody()
 * }
 * ```
 */
@Composable
fun McmContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = McmSize.contentMaxWidth,
    horizontalPadding: Dp = 0.dp,
    fullBleed: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    if (fullBleed || maxWidth <= 0.dp) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
            content = content,
        )
        return
    }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                // 顺序必须 widthIn 在前：先按 840dp 夹紧，再 fillMaxWidth 撑满被夹紧后的上限
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .then(
                    if (horizontalPadding > 0.dp) {
                        Modifier.padding(horizontal = horizontalPadding)
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )
    }
}
