package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmRadius

/**
 * 0.6 全站风格：二级 Tab 行的白卡容器（12 圆角 + 1px line2 描边 + 44dp Tab 行）。
 * 与商城排序栏同源，供视频排序、我的内容 Tab、论坛栏目条/排序栏等复用。
 */
@Composable
fun McmTabCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape),
    ) {
        content()
    }
}
